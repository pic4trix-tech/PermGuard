package com.permguard.security;

interface IPrivilegedService {
    void destroy();
    int revokePermission(String packageName, String permission);
    int grantPermission(String packageName, String permission);
    String executeShell(String command);
    String checkActiveAppOps();
    String getForegroundPackage();
}
