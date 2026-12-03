package com.example.shizuku;

interface IShizukuFileService {
    void destroy() = 16777114;

    String listDirectory(String path) = 1;
    boolean exists(String path) = 2;
    boolean mkdirs(String path) = 3;
    int extractZipToDir(String zipFilePath, String destDirPath) = 4;
    int deleteMatchingSubdirs(String baseDirPath, in String[] names) = 5;
    boolean deletePath(String targetPath) = 6;
}
