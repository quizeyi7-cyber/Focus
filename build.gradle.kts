import java.util.Base64

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  // alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}

// Ensure deterministic debug.keystore is always present so APK updates never fail with signature conflicts
val targetKeystore = file("${rootDir}/debug.keystore")
if (!targetKeystore.exists() || targetKeystore.length() == 0L) {
  val sourceB64 = listOf(
    file("${rootDir}/debug.keystore.base64"),
    file("${rootDir}/.github/signing/debug-keystore.b64")
  ).firstOrNull { it.exists() && it.length() > 0L }
  if (sourceB64 != null) {
    runCatching {
      val cleanBase64 = sourceB64.readText().replace(Regex("\\s+"), "")
      targetKeystore.writeBytes(Base64.getDecoder().decode(cleanBase64))
    }
  }
}

// Only auto-restore my-upload-key.jks from .github/signing/upload-keystore.b64 when STORE_PASSWORD matches its key password
if (System.getenv("STORE_PASSWORD") == "focusplayupload2026") {
  val targetUploadKeystore = file("${rootDir}/my-upload-key.jks")
  if (!targetUploadKeystore.exists() || targetUploadKeystore.length() == 0L) {
    val uploadSourceB64 = file("${rootDir}/.github/signing/upload-keystore.b64")
    if (uploadSourceB64.exists() && uploadSourceB64.length() > 0L) {
      runCatching {
        val cleanBase64 = uploadSourceB64.readText().replace(Regex("\\s+"), "")
        targetUploadKeystore.writeBytes(Base64.getDecoder().decode(cleanBase64))
      }
    }
  }
}
