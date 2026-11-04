// FLFEarlyLoader — 原生 OpenGL 启动加载窗口（不依赖 JavaFX）。
//
// 由 FLFHMCL Agent 在 premain 最早期启动，通过 stdin 接收进度：
//   plan <n>
//   main <0-100>
//   status <text>
//   sub <id> <title>
//   subp <id> <0-100>
//   subdone <id>
//   msg <text>
//   close
//
// 文本用 GDI 绘制到 DIB 后作为 OpenGL 纹理；进度条用 OpenGL 立即模式绘制。

#ifndef NOMINMAX
#define NOMINMAX
#endif
#include <windows.h>
#include <GL/gl.h>

#ifndef GL_BGRA
#define GL_BGRA 0x80E1
#endif

#include <algorithm>
#include <cstring>
#include <cwchar>
#include <fstream>
#include <iostream>
#include <mutex>
#include <sstream>
#include <string>
#include <thread>
#include <vector>

namespace {



constexpr int kWidth = 450;
int g_height = 260;
constexpr int kTexWidth = 1024;
constexpr int kTexHeight = 1024;

struct SubTask {
    std::string id;
    std::string title;
    int percent = 0;
    bool done = false;
};

std::mutex g_mutex;
float g_mainProgress = 0.0f;
int g_planned = 0;
std::string g_status = "正在启动 FLFHMCL";
std::vector<SubTask> g_subTasks;
std::vector<std::string> g_messages;
int g_completedSubtasks = 0;
bool g_dirty = true;
bool g_closing = false;
HWND g_hwnd = nullptr;
HDC g_memdc = nullptr;
HBITMAP g_dib = nullptr;
void* g_bits = nullptr;
GLuint g_texture = 0;
std::vector<unsigned char> g_rgba;
HFONT g_fontTitle = nullptr;
HFONT g_fontBody = nullptr;
HFONT g_fontSmall = nullptr;

std::wstring widen(const std::string& text) {
    if (text.empty()) return {};
    int size = MultiByteToWideChar(CP_UTF8, 0, text.c_str(), static_cast<int>(text.size()),
                                   nullptr, 0);
    std::wstring result(static_cast<std::size_t>(size), L'\0');
    MultiByteToWideChar(CP_UTF8, 0, text.c_str(), static_cast<int>(text.size()),
                        result.data(), size);
    return result;
}

void addMessage(const std::string& text) {
    g_messages.push_back(text);
    while (g_messages.size() > 4) {
        g_messages.erase(g_messages.begin());
    }
}

void handleLine(const std::string& line) {
    std::istringstream stream(line);
    std::string command;
    stream >> command;

    std::lock_guard<std::mutex> lock(g_mutex);
    if (command == "main") {
        int value = 0;
        stream >> value;
        g_mainProgress = std::clamp(value, 0, 100) / 100.0f;
    } else if (command == "status") {
        std::string rest;
        std::getline(stream, rest);
        if (!rest.empty() && rest.front() == ' ') rest.erase(0, 1);
        g_status = rest;
    } else if (command == "plan") {
        stream >> g_planned;
    } else if (command == "sub") {
        std::string id;
        stream >> id;
        std::string title;
        std::getline(stream, title);
        if (!title.empty() && title.front() == ' ') title.erase(0, 1);
        auto it = std::find_if(g_subTasks.begin(), g_subTasks.end(),
                               [&](const SubTask& task) { return task.id == id; });
        if (it == g_subTasks.end()) {
            g_subTasks.push_back({id, title, 0, false});
        } else {
            it->title = title;
        }
    } else if (command == "subp") {
        std::string id;
        int value = 0;
        stream >> id >> value;
        for (auto& task : g_subTasks) {
            if (task.id == id) {
                task.percent = std::clamp(value, 0, 100);
            }
        }
    } else if (command == "subdone") {
        std::string id;
        stream >> id;
        for (auto it = g_subTasks.begin(); it != g_subTasks.end(); ++it) {
            if (it->id == id) {
                g_completedSubtasks++;
                g_subTasks.erase(it);
                break;
            }
        }
    } else if (command == "msg") {
        std::string rest;
        std::getline(stream, rest);
        if (!rest.empty() && rest.front() == ' ') rest.erase(0, 1);
        addMessage(rest);
    } else if (command == "close") {
        g_closing = true;
    }
    g_dirty = true;
}

void stdinLoop() {
    std::string line;
    while (std::getline(std::cin, line)) {
        if (!line.empty() && line.back() == '\r') line.pop_back();
        handleLine(line);
        if (g_hwnd) PostMessageW(g_hwnd, WM_APP + 1, 0, 0);
    }
    std::lock_guard<std::mutex> lock(g_mutex);
    g_closing = true;
    if (g_hwnd) PostMessageW(g_hwnd, WM_APP + 1, 0, 0);
}

void renderTextTexture() {
    RECT full{0, 0, kTexWidth, kTexHeight};
    HBRUSH background = CreateSolidBrush(RGB(11, 15, 20));
    FillRect(g_memdc, &full, background);
    DeleteObject(background);

    SetBkMode(g_memdc, TRANSPARENT);
    SetTextColor(g_memdc, RGB(226, 232, 240));
    SelectObject(g_memdc, g_fontTitle);
    std::wstring title = L"FLFHMCL";
    TextOutW(g_memdc, 16, 8, title.c_str(), static_cast<int>(title.size()));

    SelectObject(g_memdc, g_fontBody);
    SetTextColor(g_memdc, RGB(148, 163, 184));
    std::wstring status = widen(g_status);
    TextOutW(g_memdc, 16, 34, status.c_str(), static_cast<int>(status.size()));

    int y = 76;
    for (const auto& task : g_subTasks) {
        SetTextColor(g_memdc, RGB(203, 213, 225));
        std::wstring text = widen(task.title);
        TextOutW(g_memdc, 16, y, text.c_str(), static_cast<int>(text.size()));
        y += 26;
    }

    int messageY = g_height - 16 - static_cast<int>(g_messages.size()) * 15;
    for (const auto& message : g_messages) {
        SetTextColor(g_memdc, RGB(100, 116, 139));
        SelectObject(g_memdc, g_fontSmall);
        std::wstring text = widen(message);
        TextOutW(g_memdc, 16, messageY, text.c_str(), static_cast<int>(text.size()));
        messageY += 15;
    }

    const auto* source = static_cast<const unsigned char*>(g_bits);
    for (int y = 0; y < kTexHeight; ++y) {
        const auto* sourceRow = source + static_cast<std::size_t>(y) * kTexWidth * 4;
        auto* targetRow = g_rgba.data() + static_cast<std::size_t>(y) * kTexWidth * 4;
        for (int x = 0; x < kTexWidth; ++x) {
            targetRow[x * 4 + 0] = sourceRow[x * 4 + 2];
            targetRow[x * 4 + 1] = sourceRow[x * 4 + 1];
            targetRow[x * 4 + 2] = sourceRow[x * 4 + 0];
            targetRow[x * 4 + 3] = 255;
        }
    }

    glBindTexture(GL_TEXTURE_2D, g_texture);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, kTexWidth, kTexHeight, 0,
                 GL_RGBA, GL_UNSIGNED_BYTE, g_rgba.data());
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
}

void drawRect(float x, float y, float width, float height, float r, float g, float b) {
    glColor3f(r, g, b);
    glBegin(GL_QUADS);
    glVertex2f(x, y);
    glVertex2f(x + width, y);
    glVertex2f(x + width, y + height);
    glVertex2f(x, y + height);
    glEnd();
}

void drawBar(float x, float y, float width, float height, float progress) {
    drawRect(x, y, width, height, 0.12f, 0.16f, 0.22f);
    drawRect(x, y, width * std::clamp(progress, 0.0f, 1.0f), height, 0.15f, 0.55f, 0.95f);
}

void draw() {
    std::lock_guard<std::mutex> lock(g_mutex);
    const int desiredHeight = std::clamp(
            96 + static_cast<int>(g_subTasks.size()) * 26 + 4 * 15 + 12, 240, 900);
    if (desiredHeight != g_height) {
        g_height = desiredHeight;
        SetWindowPos(g_hwnd, HWND_TOPMOST, 0, 0, kWidth, g_height,
                     SWP_NOMOVE | SWP_NOACTIVATE);
    }
    glViewport(0, 0, kWidth, g_height);
    glClearColor(0.043f, 0.059f, 0.078f, 1.0f);
    glClear(GL_COLOR_BUFFER_BIT);

    glMatrixMode(GL_PROJECTION);
    glLoadIdentity();
    glOrtho(0, kWidth, g_height, 0, -1, 1);
    glMatrixMode(GL_MODELVIEW);
    glLoadIdentity();

    renderTextTexture();
    glEnable(GL_TEXTURE_2D);
    glColor3f(1, 1, 1);
    glBindTexture(GL_TEXTURE_2D, g_texture);
    glBegin(GL_QUADS);
    glTexCoord2f(0.0f, 0.0f); glVertex2f(0, 0);
    glTexCoord2f(static_cast<float>(kWidth) / kTexWidth, 0.0f); glVertex2f(kWidth, 0);
    glTexCoord2f(static_cast<float>(kWidth) / kTexWidth,
                 static_cast<float>(g_height) / kTexHeight); glVertex2f(kWidth, g_height);
    glTexCoord2f(0.0f, static_cast<float>(g_height) / kTexHeight); glVertex2f(0, g_height);
    glEnd();
    glDisable(GL_TEXTURE_2D);

    if (!g_subTasks.empty() || g_completedSubtasks > 0) {
        float completed = static_cast<float>(g_completedSubtasks);
        for (const auto& task : g_subTasks) {
            completed += task.percent / 100.0f;
        }
        const int total = std::max(g_planned,
                                   g_completedSubtasks + static_cast<int>(g_subTasks.size()));
        g_mainProgress = total > 0 ? completed / total : 0.0f;
    }
    drawBar(16, 56, kWidth - 32, 6, g_mainProgress);

    int y = 92;
    for (const auto& task : g_subTasks) {
        drawBar(16, static_cast<float>(y), kWidth - 32, 4, task.percent / 100.0f);
        y += 26;
    }

    SwapBuffers(wglGetCurrentDC());
}

LRESULT CALLBACK windowProc(HWND hwnd, UINT message, WPARAM wParam, LPARAM lParam) {
    if (message == WM_APP + 1) {
        InvalidateRect(hwnd, nullptr, FALSE);
        return 0;
    }
    if (message == WM_CLOSE) {
        std::lock_guard<std::mutex> lock(g_mutex);
        g_closing = true;
        return 0;
    }
    if (message == WM_ERASEBKGND) {
        return 1;
    }
    return DefWindowProcW(hwnd, message, wParam, lParam);
}

bool initOpenGL(HWND hwnd) {
    HDC dc = GetDC(hwnd);
    PIXELFORMATDESCRIPTOR descriptor{};
    descriptor.nSize = sizeof(descriptor);
    descriptor.nVersion = 1;
    descriptor.dwFlags = PFD_DRAW_TO_WINDOW | PFD_SUPPORT_OPENGL | PFD_DOUBLEBUFFER;
    descriptor.iPixelType = PFD_TYPE_RGBA;
    descriptor.cColorBits = 32;
    descriptor.iLayerType = PFD_MAIN_PLANE;

    const int format = ChoosePixelFormat(dc, &descriptor);
    if (format == 0 || !SetPixelFormat(dc, format, &descriptor)) {
        return false;
    }
    HGLRC context = wglCreateContext(dc);
    if (!context || !wglMakeCurrent(dc, context)) {
        return false;
    }

    glGenTextures(1, &g_texture);
    glBindTexture(GL_TEXTURE_2D, g_texture);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    return true;
}

bool initTextSurface() {
    BITMAPINFO info{};
    info.bmiHeader.biSize = sizeof(BITMAPINFOHEADER);
    info.bmiHeader.biWidth = kTexWidth;
    info.bmiHeader.biHeight = -kTexHeight;  // top-down
    info.bmiHeader.biPlanes = 1;
    info.bmiHeader.biBitCount = 32;
    info.bmiHeader.biCompression = BI_RGB;

    HDC screen = GetDC(nullptr);
    g_memdc = CreateCompatibleDC(screen);
    ReleaseDC(nullptr, screen);
    if (!g_memdc) return false;

    g_dib = CreateDIBSection(g_memdc, &info, DIB_RGB_COLORS, &g_bits, nullptr, 0);
    if (!g_dib || !g_bits) return false;
    SelectObject(g_memdc, g_dib);
    g_rgba.resize(static_cast<std::size_t>(kTexWidth) * kTexHeight * 4);

    g_fontTitle = CreateFontW(-18, 0, 0, 0, FW_SEMIBOLD, FALSE, FALSE, FALSE,
                              DEFAULT_CHARSET, OUT_DEFAULT_PRECIS, CLIP_DEFAULT_PRECIS,
                              CLEARTYPE_QUALITY, DEFAULT_PITCH, L"Microsoft YaHei");
    g_fontBody = CreateFontW(-12, 0, 0, 0, FW_NORMAL, FALSE, FALSE, FALSE,
                             DEFAULT_CHARSET, OUT_DEFAULT_PRECIS, CLIP_DEFAULT_PRECIS,
                             CLEARTYPE_QUALITY, DEFAULT_PITCH, L"Microsoft YaHei");
    g_fontSmall = CreateFontW(-11, 0, 0, 0, FW_NORMAL, FALSE, FALSE, FALSE,
                              DEFAULT_CHARSET, OUT_DEFAULT_PRECIS, CLIP_DEFAULT_PRECIS,
                              CLEARTYPE_QUALITY, DEFAULT_PITCH, L"Microsoft YaHei");
    return true;
}

BOOL CALLBACK findHmclWindow(HWND hwnd, LPARAM) {
    if (!IsWindowVisible(hwnd)) {
        return TRUE;
    }
    wchar_t title[256]{};
    GetWindowTextW(hwnd, title, 256);
    if (std::wcsstr(title, L"Hello Minecraft! Launcher") != nullptr) {
        return FALSE;
    }
    return TRUE;
}

void windowWatcher() {
    while (!g_closing) {
        Sleep(300);
        if (EnumWindows(findHmclWindow, 0) == FALSE) {
            g_closing = true;
            if (g_hwnd) PostMessageW(g_hwnd, WM_APP + 1, 0, 0);
            return;
        }
    }
}

} // namespace

int WINAPI wWinMain(HINSTANCE instance, HINSTANCE, PWSTR, int) {
    SetProcessDPIAware();

    WNDCLASSEXW windowClass{};
    windowClass.cbSize = sizeof(windowClass);
    windowClass.style = CS_OWNDC;
    windowClass.lpfnWndProc = windowProc;
    windowClass.hInstance = instance;
    windowClass.hCursor = LoadCursorW(nullptr, IDC_ARROW);
    windowClass.hbrBackground = nullptr;
    windowClass.lpszClassName = L"FLFEarlyLoaderWindow";
    RegisterClassExW(&windowClass);

    RECT workArea{};
    SystemParametersInfoW(SPI_GETWORKAREA, 0, &workArea, 0);
    const int x = workArea.left + ((workArea.right - workArea.left) - kWidth) / 2;
    const int y = workArea.top + ((workArea.bottom - workArea.top) - g_height) / 2;

    g_hwnd = CreateWindowExW(WS_EX_TOPMOST, L"FLFEarlyLoaderWindow", L"FLFHMCL",
                             WS_POPUP, x, y, kWidth, g_height,
                             nullptr, nullptr, instance, nullptr);
    if (!g_hwnd) return 1;

    if (!initTextSurface() || !initOpenGL(g_hwnd)) {
        DestroyWindow(g_hwnd);
        return 2;
    }

    ShowWindow(g_hwnd, SW_SHOW);
    UpdateWindow(g_hwnd);

    std::thread reader(stdinLoop);
    reader.detach();
    std::thread watcher(windowWatcher);
    watcher.detach();

    MSG message{};
    while (!g_closing) {
        while (PeekMessageW(&message, nullptr, 0, 0, PM_REMOVE)) {
            if (message.message == WM_QUIT) {
                g_closing = true;
            }
            TranslateMessage(&message);
            DispatchMessageW(&message);
        }
        draw();
        Sleep(16);
    }

    Sleep(120);
    DestroyWindow(g_hwnd);
    return 0;
}
