package org.conscrypt;

/**
 * Test-only stand-in for the real Conscrypt provider.
 *
 * <p>Robolectric always installs a Conscrypt provider when the class is on the unit-test classpath,
 * but the app's Conscrypt ships an Android JNI library that cannot load on the JVM. Unit tests
 * therefore exclude the real artifact (see app/build.gradle.kts) and use this plain provider, which
 * keeps Robolectric's SSL setup working without any native code.
 */
public final class OpenSSLProvider extends java.security.Provider {
    public OpenSSLProvider() {
        super("Conscrypt", 1.0, "Test stub: no native code");
    }
}
