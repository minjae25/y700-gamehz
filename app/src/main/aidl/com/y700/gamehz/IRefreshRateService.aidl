package com.y700.gamehz;

interface IRefreshRateService {
    void destroy() = 16777114;
    String setPeakRefreshRate(float hz) = 1;
    String setUltraHdVision(String pkgName, boolean enabled, int upscaleF, int interpF, int baseFPS) = 2;
    String getUltraHdSnapshot() = 3;
    String getGppAppListRaw() = 4;
    String getInstalledThirdPartyPackages() = 5;
    String setRefreshRates(float hz, boolean writeAllRates, boolean writePeakRate) = 6;
}
