package com.kmp.base.core.network

/**
 * Configuration for HTTP client timeouts.
 *
 * Provides predefined configurations for different use cases:
 * - [DEFAULT]: Standard API calls (15 seconds)
 * - [FILE_UPLOAD]: Large file uploads (2 minutes)
 * - [FILE_DOWNLOAD]: Large file downloads (3 minutes)
 * - [BATCH_SYNC]: Batch operations and sync (5 minutes)
 * - [NO_TIMEOUT]: Streaming or long-running operations (unlimited)
 *
 * @param requestTimeoutMillis Maximum time for the entire request (from start to finish)
 * @param connectTimeoutMillis Maximum time to establish connection
 * @param socketTimeoutMillis Maximum time between data packets
 */
data class TimeoutConfig(
    val requestTimeoutMillis: Long = 15_000,
    val connectTimeoutMillis: Long = 15_000,
    val socketTimeoutMillis: Long = 15_000
) {
    companion object {
        /**
         * Default timeout for standard API calls (15 seconds).
         *
         * **Use cases:**
         * - Standard CRUD operations (GET, POST, PUT, DELETE)
         * - Authentication endpoints (login, logout, token refresh)
         * - List/query requests with reasonable response sizes
         * - Form submissions
         */
        val DEFAULT = TimeoutConfig()

        /**
         * Extended timeout for file uploads (2 minutes).
         *
         * **Use cases:**
         * - Image uploads (photos, avatars, up to ~10MB)
         * - Document uploads (PDFs, Word docs, up to ~10MB)
         * - Any POST/PUT with multipart/form-data content
         *
         * **Note:** For files larger than 10MB, consider using BATCH_SYNC
         * or implementing chunked upload.
         */
        val FILE_UPLOAD = TimeoutConfig(
            requestTimeoutMillis = 120_000, // 2 minutes
            connectTimeoutMillis = 30_000, // 30 seconds
            socketTimeoutMillis = 120_000 // 2 minutes
        )

        /**
         * Extended timeout for file downloads (3 minutes).
         *
         * **Use cases:**
         * - Downloading generated reports (PDF, Excel, CSV)
         * - Downloading media files (images, videos)
         * - Exporting data sets
         * - Any GET request expecting large response bodies
         *
         * **Note:** For very large files (>50MB), consider implementing
         * resumable downloads or streaming.
         */
        val FILE_DOWNLOAD = TimeoutConfig(
            requestTimeoutMillis = 180_000, // 3 minutes
            connectTimeoutMillis = 30_000, // 30 seconds
            socketTimeoutMillis = 180_000 // 3 minutes
        )

        /**
         * Long timeout for batch operations (5 minutes).
         *
         * **Use cases:**
         * - Offline data synchronization
         * - Bulk data import/export operations
         * - Batch processing requests (process multiple items server-side)
         * - Data migration or transformation endpoints
         * - Complex aggregation/reporting queries
         *
         * **Warning:** Very long operations (>5 min) should use background
         * jobs with polling instead of single long request.
         */
        val BATCH_SYNC = TimeoutConfig(
            requestTimeoutMillis = 300_000, // 5 minutes
            connectTimeoutMillis = 30_000, // 30 seconds
            socketTimeoutMillis = 300_000 // 5 minutes
        )

        /**
         * No request timeout (only connection timeout).
         *
         * **Use cases:**
         * - WebSocket connections (real-time communication)
         * - Server-Sent Events (SSE)
         * - Long-polling endpoints
         * - Streaming APIs (audio, video streams)
         *
         * **Note:** Still has 30s connection timeout to prevent hanging
         * on bad networks. The connection must be established within 30s,
         * but once established, data can flow indefinitely.
         *
         * **Warning:** Use with caution. Most mobile networks may drop
         * connections after extended idle periods.
         */
        val NO_TIMEOUT = TimeoutConfig(
            requestTimeoutMillis = Long.MAX_VALUE,
            connectTimeoutMillis = 30_000,
            socketTimeoutMillis = Long.MAX_VALUE
        )
    }
}
