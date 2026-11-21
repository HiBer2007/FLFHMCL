package com.hibernet.flfmod.api.modpack;

import java.io.IOException;
import java.nio.file.Path;

/// 整合包压缩包的稳定读取视图。
public interface FLFModpackArchive {

    Path file();

    String readText(String entry) throws IOException;
}
