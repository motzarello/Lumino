package io.github.motzarello.lumino.shizuku;

interface IGrantService {
    // Codice riservato da Shizuku per chiudere il processo del servizio.
    void destroy() = 16777114;

    int grantWriteSecureSettings(String packageName) = 1;
}
