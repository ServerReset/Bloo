package org.conscrypt;

/**
 * Test-only stand-in for the real Conscrypt hostname verifier, used with {@link OpenSSLProvider}
 * when the real Conscrypt artifact is excluded from unit tests (see app/build.gradle.kts).
 * Robolectric only needs the type and its verify entry point to install its SSL defaults.
 */
public final class OkHostnameVerifier implements javax.net.ssl.HostnameVerifier {
    public static final OkHostnameVerifier INSTANCE = new OkHostnameVerifier();

    private OkHostnameVerifier() {}

    public boolean verify(java.security.cert.X509Certificate[] certs, String host, javax.net.ssl.SSLSession session) {
        return true;
    }

    @Override
    public boolean verify(String hostname, javax.net.ssl.SSLSession session) {
        return true;
    }
}
