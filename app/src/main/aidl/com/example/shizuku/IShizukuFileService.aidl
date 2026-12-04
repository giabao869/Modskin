package com.example.shizuku;

import android.os.ParcelFileDescriptor;

interface IShizukuFileService {
    void destroy() = 16777114;

    String listDirectory(String path) = 1;
    boolean exists(String path) = 2;
    boolean mkdirs(String path) = 3;
    int extractZipToDir(String zipFilePath, String destDirPath) = 4;
    int deleteMatchingSubdirs(String baseDirPath, in String[] names) = 5;
    boolean deletePath(String targetPath) = 6;
    int extractTarFromPath(String tarFilePath, String destDirPath) = 7;
    int extractTarFromFd(in ParcelFileDescriptor pfd, String destDirPath) = 8;
    String extractArchiveFromPathDetailed(String archivePath, String destDirPath, boolean cleanModDirsFirst) = 9;
    String extractArchiveFromFdDetailed(in ParcelFileDescriptor pfd, String destDirPath, boolean cleanModDirsFirst) = 10;
}
