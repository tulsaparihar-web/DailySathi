package com.parihardigitallabs.dailysathi

import android.content.Context
import com.parihardigitallabs.dailysathi.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL

data class MarketplaceProvider(
    val id: String,
    val businessName: String,
    val category: String,
    val contactName: String,
    val phone: String,
    val city: String,
    val area: String,
    val description: String
)

data class MarketplaceSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val phone: String = "",
    val expiresAtMillis: Long = 0L
)

data class NearbyRepairProvider(
    val id: String,
    val businessName: String,
    val category: String,
    val contactName: String,
    val phone: String,
    val city: String,
    val area: String,
    val description: String,
    val verificationLevel: String,
    val averageRating: Double,
    val reviewCount: Int,
    val availabilityStatus: String,
    val openingHours: String,
    val rentalTerms: String,
    val distanceKm: Double
)

data class NeighborhoodListing(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val listingType: String,
    val itemCondition: String,
    val priceInr: Double,
    val swapPreferences: String,
    val status: String,
    val city: String,
    val area: String,
    val createdAt: String,
    val distanceKm: Double
)

data class ProviderCommunityReview(
    val rating: Int,
    val reviewText: String,
    val createdAt: String
)

data class ProviderRateCard(
    val serviceName: String,
    val minRate: Double,
    val maxRate: Double,
    val rateUnit: String,
    val notes: String
)

class MarketplaceApi {
    private val baseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val apiKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") && apiKey.isNotBlank()

    suspend fun createAnonymousSession(): MarketplaceSession = withContext(Dispatchers.IO) {
        val response = request("/auth/v1/signup", "POST", JSONObject()) as? JSONObject
            ?: error("Invalid anonymous sign-in response")
        sessionFromAuthResponse(response)
    }

    suspend fun restoreOrCreateAnonymousSession(context: Context): MarketplaceSession = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("marketplace_auth", Context.MODE_PRIVATE)
        val access = prefs.getString("access_token", null).orEmpty()
        val refresh = prefs.getString("refresh_token", null).orEmpty()
        val userId = prefs.getString("user_id", null).orEmpty()
        val expiry = prefs.getLong("expires_at", 0L)
        if (access.isNotBlank() && userId.isNotBlank() && expiry > System.currentTimeMillis() + 60_000L) {
            return@withContext MarketplaceSession(access, refresh, userId, "", expiry)
        }
        val restored = if (refresh.isNotBlank()) runCatching {
            val response = request(
                "/auth/v1/token?grant_type=refresh_token",
                "POST",
                JSONObject().put("refresh_token", refresh)
            ) as? JSONObject ?: error("Invalid session refresh response")
            sessionFromAuthResponse(response)
        }.getOrNull() else null
        val session = restored ?: createAnonymousSession()
        prefs.edit()
            .putString("access_token", session.accessToken)
            .putString("refresh_token", session.refreshToken)
            .putString("user_id", session.userId)
            .putLong("expires_at", session.expiresAtMillis)
            .apply()
        session
    }

    private fun sessionFromAuthResponse(response: JSONObject): MarketplaceSession {
        val user = response.optJSONObject("user") ?: error("Anonymous sign-in did not return a user")
        val expiresAt = System.currentTimeMillis() + response.optLong("expires_in", 3600L) * 1000L
        return MarketplaceSession(
            accessToken = response.getString("access_token"),
            refreshToken = response.optString("refresh_token"),
            userId = user.getString("id"),
            phone = user.optString("phone", ""),
            expiresAtMillis = expiresAt
        )
    }

    suspend fun requestPhoneOtp(phone: String) = withContext(Dispatchers.IO) {
        request(
            path = "/auth/v1/otp",
            method = "POST",
            body = JSONObject().put("phone", phone).put("create_user", true)
        )
    }

    suspend fun verifyPhoneOtp(phone: String, code: String): MarketplaceSession = withContext(Dispatchers.IO) {
        val result = request(
            path = "/auth/v1/verify",
            method = "POST",
            body = JSONObject().put("phone", phone).put("token", code).put("type", "sms")
        )
        val response = result as? JSONObject ?: error("Invalid OTP verification response")
        val user = response.getJSONObject("user")
        MarketplaceSession(
            accessToken = response.getString("access_token"),
            refreshToken = response.optString("refresh_token"),
            userId = user.getString("id"),
            phone = user.optString("phone", phone)
        )
    }

    suspend fun listApprovedProviders(
        session: MarketplaceSession?,
        category: String,
        city: String,
        area: String,
        searchText: String = ""
    ): List<MarketplaceProvider> = withContext(Dispatchers.IO) {
        val query = buildString {
            append("/rest/v1/service_providers?select=id,business_name,category,contact_name,phone,city,area,description")
            append("&status=eq.approved")
            if (category.isNotBlank() && category != "All") append("&category=eq.${encode(category)}")
            if (city.isNotBlank()) append("&city=ilike.*${encode(city)}*")
            if (area.isNotBlank()) append("&area=ilike.*${encode(area)}*")
            if (searchText.isNotBlank()) {
                val term = encode(searchText.trim())
                append("&or=(business_name.ilike.*$term*,contact_name.ilike.*$term*,category.ilike.*$term*)")
            }
            append("&order=created_at.desc&limit=100")
        }
        val result = request(path = query, method = "GET", accessToken = session?.accessToken)
        val rows = result as? JSONArray ?: JSONArray()
        (0 until rows.length()).map { index ->
            val item = rows.getJSONObject(index)
            MarketplaceProvider(
                id = item.getString("id"),
                businessName = item.getString("business_name"),
                category = item.getString("category"),
                contactName = item.getString("contact_name"),
                phone = item.getString("phone"),
                city = item.getString("city"),
                area = item.getString("area"),
                description = item.optString("description")
            )
        }
    }

    suspend fun submitProvider(
        businessName: String,
        category: String,
        contactName: String,
        phone: String,
        city: String,
        area: String,
        description: String
    ) = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("business_name", businessName)
            .put("category", category)
            .put("contact_name", contactName)
            .put("phone", phone)
            .put("city", city)
            .put("area", area)
            .put("description", description)
            .put("status", "pending")
        request(
            path = "/rest/v1/service_providers",
            method = "POST",
            body = body,
            prefer = "return=minimal"
        )
    }


    suspend fun submitVerifiedProvider(
        session: MarketplaceSession,
        businessName: String,
        category: String,
        contactName: String,
        phone: String,
        city: String,
        area: String,
        description: String,
        latitude: Double,
        longitude: Double,
        availabilityStatus: String = "unknown",
        openingHours: String = "",
        rentalTerms: String = ""
    ): String = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("owner_id", session.userId)
            .put("business_name", businessName.trim())
            .put("category", category)
            .put("contact_name", contactName.trim())
            .put("phone", phone.trim())
            .put("city", city.trim())
            .put("area", area.trim())
            .put("description", description.trim())
            .put("availability_status", availabilityStatus)
            .put("opening_hours", openingHours.trim())
            .put("rental_terms", rentalTerms.trim())
            .put("status", "pending")
        val response = request(
            "/rest/v1/service_providers",
            "POST",
            body,
            session.accessToken,
            prefer = "return=representation"
        ) as? JSONArray ?: error("Provider application response was invalid.")
        val providerId = response.optJSONObject(0)?.optString("id").orEmpty()
        check(providerId.isNotBlank()) { "Provider application did not return an ID." }
        setNeighborhoodServiceLocation(session, providerId, latitude, longitude)
        providerId
    }

    suspend fun setNeighborhoodServiceLocation(
        session: MarketplaceSession, providerId: String, latitude: Double, longitude: Double
    ) = withContext(Dispatchers.IO) {
        request(
            "/rest/v1/rpc/set_neighborhood_service_location",
            "POST",
            JSONObject()
                .put("p_provider_id", providerId)
                .put("p_latitude", latitude)
                .put("p_longitude", longitude),
            session.accessToken
        )
    }

    suspend fun listNearbyRepairProviders(
        latitude: Double, longitude: Double, radiusKm: Double = 3.0, category: String? = null
    ): List<NearbyRepairProvider> = withContext(Dispatchers.IO) {
        require(radiusKm in 2.0..10.0) { "Search radius must be between 2 and 10 km." }
        val body = JSONObject()
            .put("p_latitude", latitude)
            .put("p_longitude", longitude)
            .put("p_radius_km", radiusKm)
            .put("p_category", category?.takeIf { it.isNotBlank() && it != "All" })
        val rows = request("/rest/v1/rpc/find_nearby_service_providers", "POST", body) as? JSONArray
            ?: JSONArray()
        (0 until rows.length()).map { index ->
            val item = rows.getJSONObject(index)
            NearbyRepairProvider(
                id = item.getString("id"),
                businessName = item.getString("business_name"),
                category = item.getString("category"),
                contactName = item.optString("contact_name"),
                phone = item.optString("phone"),
                city = item.optString("city"),
                area = item.optString("area"),
                description = item.optString("description"),
                verificationLevel = item.optString("verification_level", "unverified"),
                averageRating = item.optDouble("average_rating", 0.0),
                reviewCount = item.optInt("review_count", 0),
                availabilityStatus = item.optString("availability_status", "unknown"),
                openingHours = item.optString("opening_hours"),
                rentalTerms = item.optString("rental_terms"),
                distanceKm = item.optDouble("distance_km", 0.0)
            )
        }
    }

    suspend fun listNearbyListings(
        latitude: Double, longitude: Double, radiusKm: Double = 3.0, category: String? = null
    ): List<NeighborhoodListing> = withContext(Dispatchers.IO) {
        require(radiusKm in 2.0..10.0) { "Search radius must be between 2 and 10 km." }
        val body = JSONObject()
            .put("p_latitude", latitude)
            .put("p_longitude", longitude)
            .put("p_radius_km", radiusKm)
            .put("p_category", category?.takeIf { it.isNotBlank() && it != "All" })
        val rows = request("/rest/v1/rpc/find_nearby_neighborhood_listings", "POST", body) as? JSONArray
            ?: JSONArray()
        (0 until rows.length()).map { index ->
            val item = rows.getJSONObject(index)
            NeighborhoodListing(
                id = item.getString("id"),
                title = item.getString("title"),
                description = item.optString("description"),
                category = item.getString("category"),
                listingType = item.getString("listing_type"),
                itemCondition = item.getString("item_condition"),
                priceInr = item.optDouble("price_inr", 0.0),
                swapPreferences = item.optString("swap_preferences"),
                status = item.optString("status", "active"),
                city = item.optString("city"),
                area = item.optString("area"),
                createdAt = item.optString("created_at"),
                distanceKm = item.optDouble("distance_km", 0.0)
            )
        }
    }

    suspend fun listMyNeighborhoodListings(session: MarketplaceSession): List<NeighborhoodListing> =
        withContext(Dispatchers.IO) {
            val rows = request(
                "/rest/v1/neighborhood_listings?select=id,title,description,category,listing_type,item_condition,price_inr,swap_preferences,status,city,area,created_at&seller_id=eq.${encode(session.userId)}&order=created_at.desc&limit=50",
                "GET",
                accessToken = session.accessToken
            ) as? JSONArray ?: JSONArray()
            (0 until rows.length()).map { index ->
                val item = rows.getJSONObject(index)
                NeighborhoodListing(
                    id = item.getString("id"),
                    title = item.getString("title"),
                    description = item.optString("description"),
                    category = item.getString("category"),
                    listingType = item.getString("listing_type"),
                    itemCondition = item.getString("item_condition"),
                    priceInr = item.optDouble("price_inr", 0.0),
                    swapPreferences = item.optString("swap_preferences"),
                    status = item.optString("status", "pending"),
                    city = item.getString("city"),
                    area = item.getString("area"),
                    createdAt = item.optString("created_at"),
                    distanceKm = 0.0
                )
            }
        }

    suspend fun createNeighborhoodListing(
        session: MarketplaceSession,
        title: String, description: String, category: String, listingType: String,
        itemCondition: String, priceInr: Double, swapPreferences: String,
        contactPhone: String, city: String, area: String,
        latitude: Double, longitude: Double
    ): String = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("p_title", title.trim())
            .put("p_description", description.trim())
            .put("p_category", category)
            .put("p_listing_type", listingType)
            .put("p_item_condition", itemCondition)
            .put("p_price_inr", priceInr)
            .put("p_swap_preferences", swapPreferences.trim())
            .put("p_contact_phone", contactPhone.trim())
            .put("p_city", city.trim())
            .put("p_area", area.trim())
            .put("p_latitude", latitude)
            .put("p_longitude", longitude)
        request("/rest/v1/rpc/create_neighborhood_listing", "POST", body, session.accessToken) as? String
            ?: error("The listing could not be created.")
    }

    suspend fun getNeighborhoodListingContact(session: MarketplaceSession, listingId: String): String =
        withContext(Dispatchers.IO) {
            request(
                "/rest/v1/rpc/get_neighborhood_listing_contact",
                "POST",
                JSONObject().put("p_listing_id", listingId),
                session.accessToken
            ) as? String ?: error("Seller contact is not available.")
        }

    suspend fun updateNeighborhoodListingStatus(
        session: MarketplaceSession, listingId: String, status: String
    ) = withContext(Dispatchers.IO) {
        require(status in setOf("reserved", "sold", "removed"))
        request(
            "/rest/v1/rpc/set_neighborhood_listing_status",
            "POST",
            JSONObject().put("p_listing_id", listingId).put("p_status", status),
            session.accessToken
        )
    }

    suspend fun getProviderRates(providerId: String): List<ProviderRateCard> =
        withContext(Dispatchers.IO) {
            val rows = request(
                "/rest/v1/service_provider_rates?select=service_name,min_rate,max_rate,rate_unit,notes&provider_id=eq.${encode(providerId)}&is_active=eq.true&order=service_name.asc&limit=50",
                "GET"
            ) as? JSONArray ?: JSONArray()
            (0 until rows.length()).map { index ->
                val item = rows.getJSONObject(index)
                ProviderRateCard(
                    serviceName = item.optString("service_name"),
                    minRate = item.optDouble("min_rate", 0.0),
                    maxRate = item.optDouble("max_rate", 0.0),
                    rateUnit = item.optString("rate_unit", "per job"),
                    notes = item.optString("notes")
                )
            }
        }

    suspend fun getProviderReviews(providerId: String): List<ProviderCommunityReview> =
        withContext(Dispatchers.IO) {
            val rows = request(
                "/rest/v1/rpc/get_service_provider_reviews",
                "POST",
                JSONObject().put("p_provider_id", providerId)
            ) as? JSONArray ?: JSONArray()
            (0 until rows.length()).map { index ->
                val item = rows.getJSONObject(index)
                ProviderCommunityReview(
                    rating = item.optInt("rating"),
                    reviewText = item.optString("review_text"),
                    createdAt = item.optString("created_at")
                )
            }
        }

    suspend fun submitProviderReview(
        session: MarketplaceSession, providerId: String, rating: Int, reviewText: String
    ) = withContext(Dispatchers.IO) {
        require(rating in 1..5)
        request(
            "/rest/v1/service_provider_reviews?on_conflict=provider_id,reviewer_id",
            "POST",
            JSONObject()
                .put("provider_id", providerId)
                .put("reviewer_id", session.userId)
                .put("rating", rating)
                .put("review_text", reviewText.take(500)),
            session.accessToken,
            prefer = "resolution=merge-duplicates,return=minimal"
        )
    }

    suspend fun reportServiceProvider(
        session: MarketplaceSession, providerId: String, reason: String, details: String = ""
    ) = withContext(Dispatchers.IO) {
        require(reason in setOf("spam", "fraud", "unsafe", "misleading", "other"))
        request(
            "/rest/v1/service_provider_reports",
            "POST",
            JSONObject()
                .put("provider_id", providerId)
                .put("reporter_id", session.userId)
                .put("reason", reason)
                .put("details", details.take(500)),
            session.accessToken,
            prefer = "return=minimal"
        )
    }

    suspend fun reportNeighborhoodListing(
        session: MarketplaceSession, listingId: String, reason: String, details: String = ""
    ) = withContext(Dispatchers.IO) {
        require(reason in setOf("spam", "fraud", "unsafe", "prohibited", "other"))
        request(
            "/rest/v1/neighborhood_listing_reports",
            "POST",
            JSONObject()
                .put("listing_id", listingId)
                .put("reporter_id", session.userId)
                .put("reason", reason)
                .put("details", details.take(500)),
            session.accessToken,
            prefer = "return=minimal"
        )
    }

    private fun request(
        path: String,
        method: String,
        body: JSONObject? = null,
        accessToken: String? = null,
        prefer: String? = null
    ): Any = run {
        check(isConfigured) { "Marketplace backend is not configured. Add SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY to local.properties." }
        val connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("apikey", apiKey)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer ${accessToken ?: apiKey}")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            if (prefer != null) setRequestProperty("Prefer", prefer)
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = runCatching { JSONObject(response).optString("message").ifBlank { response } }
                    .getOrDefault(response)
                error(message.ifBlank { "Marketplace request failed ($status)" })
            }
            when {
                response.isBlank() -> JSONObject()
                response.trimStart().startsWith("[") -> JSONArray(response)
                else -> JSONTokener(response).nextValue()
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8.name())
}
