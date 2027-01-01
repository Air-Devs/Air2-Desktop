package dev.airdevs.air2.core.plugin

/** 插件安装 / 校验错误码（与 iOS 契约同名；桌面端补充包处理相关错误码）。 */
object PluginErrors {
    const val INVALID_MANIFEST = "E_INVALID_MANIFEST"
    const val FORMAT_VERSION = "E_FORMAT_VERSION"
    const val TYPE_UNSUPPORTED = "E_TYPE_UNSUPPORTED"
    const val PLATFORM = "E_PLATFORM"
    const val API_VERSION = "E_API_VERSION"
    const val HOST_VERSION = "E_HOST_VERSION"
    const val UNKNOWN_PERMISSION = "E_UNKNOWN_PERMISSION"
    const val PERMISSION_COMBO = "E_PERMISSION_COMBO"
    const val PERMISSION_REQUIRED = "E_PERMISSION_REQUIRED"
    const val PERMISSION_NOT_ALLOWED = "E_PERMISSION_NOT_ALLOWED"
    const val SAME_VERSION_DIFFERENT_CONTENT = "E_SAME_VERSION_DIFFERENT_CONTENT"
    const val DOWNGRADE = "E_DOWNGRADE"
    const val DEPENDENCY = "E_DEPENDENCY"
    const val MISSING_MANIFEST = "E_MISSING_MANIFEST"
    const val MANIFEST_ENCODING = "E_MANIFEST_ENCODING"
    const val EXTRA_MANIFEST = "E_EXTRA_MANIFEST"
    const val LEGACY_SIGNATURE = "E_LEGACY_SIGNATURE"
    const val UNSAFE_PATH = "E_UNSAFE_PATH"
    const val INVALID_PACKAGE = "E_INVALID_PACKAGE"
    const val TOO_LARGE = "E_TOO_LARGE"
    const val FILE_SET_MISMATCH = "E_FILE_SET_MISMATCH"
    const val HASH_MISMATCH = "E_HASH_MISMATCH"
    const val PACKAGE_CHANGED = "E_PACKAGE_CHANGED"
    const val INSTALL_FAILED = "E_INSTALL_FAILED"
    const val ROLLBACK_UNAVAILABLE = "E_ROLLBACK_UNAVAILABLE"
    const val NOT_FOUND = "E_NOT_FOUND"
    const val ITEM_KEY_MISSING = "E_ITEM_KEY_MISSING"
    const val NATIVE_UNSUPPORTED = "E_NATIVE_UNSUPPORTED"
}

class PluginException(val code: String, message: String) : Exception(message) {
    fun display(): String = "[$code] $message"
}
