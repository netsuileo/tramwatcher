# Ktor discovers its HTTP engine through Java's ServiceLoader.
-keep class * implements io.ktor.client.HttpClientEngineContainer { public <init>(); }
