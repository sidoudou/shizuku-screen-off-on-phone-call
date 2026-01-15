package com.olegsvs.screenoffonphonecall;

interface IScreenOffService {
    void destroy() = 16777114;
    void exit() = 1;
    void turnScreenOff() = 2;
    void turnScreenOn() = 3;
    boolean isScreenOn() = 4;
    String getServiceInfo() = 5;
}
