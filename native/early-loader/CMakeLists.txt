cmake_minimum_required(VERSION 3.25)
project(FLFEarlyLoader LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

if(MSVC)
    add_compile_options(/utf-8)
endif()

add_executable(FLFEarlyLoader WIN32 main.cpp)
target_compile_definitions(FLFEarlyLoader PRIVATE UNICODE _UNICODE)
target_link_libraries(FLFEarlyLoader PRIVATE opengl32 gdi32 user32)
