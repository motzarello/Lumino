package io.github.motzarello.lumino.shizuku;

interface IGrantService {
    // Transaction code reserved by Shizuku to end the service process.
    void destroy() = 16777114;

    int grantWriteSecureSettings(String packageName) = 1;
}
