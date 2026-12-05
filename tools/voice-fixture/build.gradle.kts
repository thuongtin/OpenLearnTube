// Included only by the disposable voice-lab runner. No network or microphone permission.
plugins { id("com.android.application") }
android {
    namespace = "lab.openlearn.voice"
    compileSdk = 36
    defaultConfig { applicationId = "lab.openlearn.voice"; minSdk = 28; targetSdk = 35 }
}
