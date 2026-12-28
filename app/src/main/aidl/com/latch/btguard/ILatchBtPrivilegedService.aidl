package com.latch.btguard;

interface ILatchBtPrivilegedService {
    boolean connectAudio(String macAddress);
    boolean disconnectDevice(String macAddress);
    boolean isAudioConnected(String macAddress);
    boolean disableBluetooth();
    void destroy();
}
