# Response Transformer Examples

## Example 1: GitHub API (Direct REST)

GitHub's API returns data directly without a wrapper.

```kotlin
// GitHub API models
@Serializable
data class GitHubUser(
    val login: String,
    val id: Int,
    val name: String?,
    val email: String?
)

@Serializable
data class GitHubRepo(
    val id: Int,
    val name: String,
    val description: String?,
    val stars: Int
)

// Data source using DirectTransformer
class GitHubDataSource : BaseRemoteDataSource() {
    override val responseTransformer = DirectTransformer()

    suspend fun getUser(username: String): NetworkResult<GitHubUser> {
        return getWithTransformer("/users/$username")
    }

    suspend fun getUserRepos(username: String): NetworkResult<List<GitHubRepo>> {
        return getWithTransformer("/users/$username/repos")
    }
}

// Usage
val github = GitHubDataSource()
when (val result = github.getUser("torvalds")) {
    is NetworkResult.Success -> println("User: ${result.data?.name}")
    is NetworkResult.Error -> println("Error: ${result.exception}")
}
```

## Example 2: Stripe API (Nested Objects)

Stripe returns data in a nested structure.

```kotlin
// Stripe response format
@Serializable
data class StripeResponse<T>(
    val `object`: String,  // "list" or single object
    val data: T,
    val has_more: Boolean = false,
    val url: String? = null
)

// Custom Stripe transformer
class StripeTransformer : ResponseTransformer {
    override suspend fun <T> transform(response: HttpResponse): NetworkResult<T> {
        return try {
            when {
                // Check if it's a list response
                response.bodyAsText().contains("\"object\":\"list\"") -> {
                    val stripeResponse = response.body<StripeResponse<T>>()
                    NetworkResult.Success(stripeResponse.data)
                }
                // Single object response
                else -> {
                    val data = response.body<T>()
                    NetworkResult.Success(data)
                }
            }
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e
            )
        }
    }
}

// Stripe models
@Serializable
data class StripeCustomer(
    val id: String,
    val email: String,
    val name: String?
)

@Serializable
data class StripeCharge(
    val id: String,
    val amount: Long,
    val currency: String,
    val status: String
)

// Data source
class StripeDataSource : BaseRemoteDataSource() {
    override val responseTransformer = StripeTransformer()

    suspend fun getCustomer(customerId: String): NetworkResult<StripeCustomer> {
        return getWithTransformer("/customers/$customerId")
    }

    suspend fun listCharges(): NetworkResult<List<StripeCharge>> {
        return getWithTransformer("/charges")
    }
}
```

## Example 3: Firebase REST API

Firebase uses a unique data structure.

```kotlin
// Firebase response format
@Serializable
data class FirebaseResponse<T>(
    val name: String? = null,  // Push key
    val data: T? = null
)

// Firebase transformer
class FirebaseTransformer : ResponseTransformer {
    override suspend fun <T> transform(response: HttpResponse): NetworkResult<T> {
        return try {
            val bodyText = response.bodyAsText()

            // Firebase returns different formats
            when {
                // Push response: {"name": "-Key123"}
                bodyText.contains("\"name\"") && !bodyText.contains("\"data\"") -> {
                    val firebase = response.body<FirebaseResponse<T>>()
                    @Suppress("UNCHECKED_CAST")
                    NetworkResult.Success(firebase.name as T)
                }
                // Regular data response
                else -> {
                    val data = response.body<T>()
                    NetworkResult.Success(data)
                }
            }
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e
            )
        }
    }
}

// Models
@Serializable
data class FirebaseUser(
    val uid: String,
    val displayName: String?,
    val email: String?
)

// Data source
class FirebaseDataSource : BaseRemoteDataSource() {
    override val responseTransformer = FirebaseTransformer()

    suspend fun createUser(user: FirebaseUser): NetworkResult<String> {
        return postWithTransformer("/users.json", user)
    }

    suspend fun getUser(uid: String): NetworkResult<FirebaseUser> {
        return getWithTransformer("/users/$uid.json")
    }
}
```

## Example 4: SOAP/XML Web Service

```kotlin
// XML models (using kotlinx-serialization-xml or custom parsing)
data class SoapEnvelope<T>(
    val body: SoapBody<T>
)

data class SoapBody<T>(
    val response: T
)

// Custom SOAP transformer
class SoapTransformer : XmlTransformer() {
    override suspend fun <T> transform(response: HttpResponse): NetworkResult<T> {
        return try {
            val xmlContent = response.bodyAsText()

            // Extract data from SOAP envelope
            val data = parseSOAP<T>(xmlContent)
            NetworkResult.Success(data)
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e
            )
        }
    }

    private fun <T> parseSOAP(xml: String): T {
        // Implement SOAP parsing using XML library
        // Example with basic string parsing (use proper XML lib in production)
        TODO("Implement with kotlinx-serialization-xml or other XML library")
    }
}

// Usage
class WeatherDataSource : BaseRemoteDataSource() {
    override val responseTransformer = SoapTransformer()

    suspend fun getWeather(city: String): NetworkResult<WeatherData> {
        val soapBody = """
            <?xml version="1.0"?>
            <soap:Envelope xmlns:soap="http://www.w3.org/2003/05/soap-envelope">
              <soap:Body>
                <GetWeather>
                  <City>$city</City>
                </GetWeather>
              </soap:Body>
            </soap:Envelope>
        """.trimIndent()

        return postWithTransformer("/weather.asmx", soapBody)
    }
}
```

## Example 5: Multiple Backends in One App

```kotlin
// Your main backend - Standard REST
class MainBackendDataSource : BaseRemoteDataSource() {
    // Uses default StandardRestTransformer

    suspend fun login(email: String, password: String): NetworkResult<LoginResponse> {
        return post("/auth/login", LoginRequest(email, password))
    }
}

// Third-party analytics - GraphQL
class AnalyticsDataSource : BaseRemoteDataSource() {
    override val responseTransformer = GraphQLTransformer()

    @Serializable
    data class EventData(val trackEvent: Boolean)

    suspend fun trackEvent(name: String, properties: Map<String, String>): NetworkResult<EventData> {
        val query = """
            mutation {
              trackEvent(name: "$name", properties: ${propertiesJson(properties)}) {
                success
              }
            }
        """.trimIndent()

        return postWithTransformer(
            "/graphql",
            mapOf("query" to query)
        )
    }
}

// Payment provider - Direct REST
class PaymentDataSource : BaseRemoteDataSource() {
    override val responseTransformer = DirectTransformer()

    suspend fun createPayment(amount: Double): NetworkResult<PaymentResult> {
        return postWithTransformer(
            "/payments",
            mapOf("amount" to amount, "currency" to "USD")
        )
    }
}

// Legacy system - Custom format
class LegacySystemDataSource : BaseRemoteDataSource() {
    override val responseTransformer = object : ResponseTransformer {
        override suspend fun <T> transform(response: HttpResponse): NetworkResult<T> {
            // Handle legacy format
            val body = response.bodyAsText()
            // Parse and transform...
            TODO()
        }
    }

    suspend fun syncData(): NetworkResult<SyncResult> {
        return postWithTransformer("/sync")
    }
}

// Use in your repository
class UserRepository(
    private val mainBackend: MainBackendDataSource,
    private val analytics: AnalyticsDataSource,
    private val payment: PaymentDataSource,
    private val legacy: LegacySystemDataSource
) {
    suspend fun login(email: String, password: String): DataResult<User> {
        // Standard REST call
        val loginResult = mainBackend.login(email, password)

        if (loginResult is NetworkResult.Success) {
            // Track with GraphQL
            analytics.trackEvent("user_login", mapOf("email" to email))
        }

        return when (loginResult) {
            is NetworkResult.Success -> DataResult.Success(loginResult.data?.user)
            is NetworkResult.Error -> DataResult.Error(loginResult.apiError)
        }
    }

    suspend fun purchasePremium(): DataResult<PurchaseResult> {
        // Direct REST payment
        val paymentResult = payment.createPayment(9.99)

        // Sync with legacy system
        if (paymentResult is NetworkResult.Success) {
            legacy.syncData()
        }

        return when (paymentResult) {
            is NetworkResult.Success -> DataResult.Success(paymentResult.data)
            is NetworkResult.Error -> DataResult.Error(paymentResult.apiError)
        }
    }
}
```

## Example 6: Conditional Transformer Based on Endpoint

```kotlin
class SmartDataSource : BaseRemoteDataSource() {
    // Default transformer
    override val responseTransformer = StandardRestTransformer()

    // Different endpoints use different formats
    suspend fun getInternalData(): NetworkResult<InternalData> {
        // Use default StandardRestTransformer
        return getWithTransformer("/internal/data")
    }

    suspend fun getExternalData(): NetworkResult<ExternalData> {
        // Override for external API
        return getWithTransformer(
            path = "/external/data",
            transformer = DirectTransformer()
        )
    }

    suspend fun getGraphQLData(query: String): NetworkResult<GraphQLData> {
        // Override for GraphQL endpoint
        return postWithTransformer(
            path = "/graphql",
            body = mapOf("query" to query),
            transformer = GraphQLTransformer()
        )
    }
}
```

## Example 7: Error Response Transformationtion

```kotlin
// Custom error format
@Serializable
data class CustomErrorResponse(
    val error_code: String,
    val error_message: String,
    val error_details: Map<String, String>? = null
)

class CustomErrorTransformer : ResponseTransformer {
    override suspend fun <T> transform(response: HttpResponse): NetworkResult<T> {
        return try {
            if (response.status.isSuccess()) {
                val data = response.body<T>()
                NetworkResult.Success(data)
            } else {
                // Parse custom error format
                val error = response.body<CustomErrorResponse>()

                NetworkResult.Error(
                    code = response.status.value,
                    apiError = ApiError(
                        code = error.error_code,
                        messageKey = error.error_message,
                        severity = when {
                            response.status.value >= 500 -> ErrorSeverity.HIGH
                            response.status.value >= 400 -> ErrorSeverity.MEDIUM
                            else -> ErrorSeverity.LOW
                        },
                        action = ErrorAction.SHOW_MESSAGE,
                        details = error.error_details ?: emptyMap()
                    )
                )
            }
        } catch (e: Exception) {
            NetworkResult.Error(
                code = response.status.value,
                exception = e
            )
        }
    }
}
```

## Example 8: Versioned API Support

```kotlin
// Support multiple API versions with different formats
class VersionedDataSource : BaseRemoteDataSource() {
    private val v1Transformer = StandardRestTransformer()  // ApiResponse<T>
    private val v2Transformer = DirectTransformer()        // Direct data

    suspend fun getUserV1(id: Int): NetworkResult<User> {
        return getWithTransformer(
            path = "/v1/users/$id",
            transformer = v1Transformer
        )
    }

    suspend fun getUserV2(id: Int): NetworkResult<User> {
        return getWithTransformer(
            path = "/v2/users/$id",
            transformer = v2Transformer
        )
    }

    // Migration helper: try V2, fallback to V1
    suspend fun getUser(id: Int): NetworkResult<User> {
        val v2Result = getUserV2(id)
        return if (v2Result is NetworkResult.Error && v2Result.code == 404) {
            getUserV1(id)  // Fallback to V1
        } else {
            v2Result
        }
    }
}
```

These examples demonstrate the flexibility of the response transformer system for handling various real-world API scenarios.
