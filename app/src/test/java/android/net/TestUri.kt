package android.net

import android.os.Parcel

/**
 * Minimal JVM-safe [Uri] implementation for pure JUnit 4 unit tests.
 * Placed in `package android.net` to access the package-private `Uri()` constructor.
 */
class TestUri(private val raw: String) : Uri() {
    override fun isHierarchical(): Boolean = !raw.startsWith("opaque:")
    override fun isRelative(): Boolean = !raw.contains("://")
    override fun getSchemeSpecificPart(): String = raw.substringAfter(':', raw)
    override fun getEncodedSchemeSpecificPart(): String = schemeSpecificPart
    override fun getScheme(): String? = raw.substringBefore("://", "").ifEmpty { null }
    override fun getAuthority(): String? = null
    override fun getEncodedAuthority(): String? = null
    override fun getUserInfo(): String? = null
    override fun getEncodedUserInfo(): String? = null
    override fun getHost(): String? = null
    override fun getPort(): Int = -1
    override fun getPath(): String? = raw.substringAfter("://", raw)
    override fun getEncodedPath(): String? = path
    override fun getQuery(): String? = null
    override fun getEncodedQuery(): String? = null
    override fun getFragment(): String? = null
    override fun getEncodedFragment(): String? = null
    override fun getPathSegments(): MutableList<String> = mutableListOf()
    override fun getLastPathSegment(): String? = raw.substringAfterLast('/')
    override fun buildUpon(): Builder = throw UnsupportedOperationException("Not implemented in TestUri")
    override fun describeContents(): Int = 0
    override fun writeToParcel(dest: Parcel, flags: Int) {
        throw UnsupportedOperationException("Not implemented in TestUri")
    }

    override fun toString(): String = raw

    override fun equals(other: Any?): Boolean =
        this === other || (other is TestUri && raw == other.raw)

    override fun hashCode(): Int = raw.hashCode()
}
