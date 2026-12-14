package com.parihardigitallabs.dailysathi

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

private val MarketplaceNavy = Color(0xFF123B50)
private val MarketplaceTeal = Color(0xFF168D87)
private val MarketplaceBlue = Color(0xFF2876C7)
private val MarketplaceMuted = Color(0xFF64748B)
private val MarketplaceSurface = Color.White

private val resaleCategories = listOf(
    "Furniture", "Kids items", "Electronics", "Mobile & Accessories",
    "Home Appliances", "Books & Stationery", "Home & Kitchen",
    "Clothing", "Groceries", "Sports & Hobby", "Tools & Equipment",
    "Vehicles & Parts", "Other"
)

private fun matchesDiscoveryQuery(query: String, fields: List<String>): Boolean {
    val ignored = setOf("need", "find", "near", "nearby", "me", "a", "an", "the", "for", "please", "want", "looking", "in", "my", "around")
    val terms = query.lowercase().split(Regex("\\s+")).filter { it.length > 1 && it !in ignored }
    if (terms.isEmpty()) return true
    val searchable = fields.joinToString(" ").lowercase()
    return terms.any { searchable.contains(it) }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun NeighborhoodMarketplaceScreen(hindi: Boolean, modifier: Modifier = Modifier, initialSection: String = "repair") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { MarketplaceApi() }
    var section by remember(initialSection) { mutableStateOf(initialSection) }
    var radius by remember { mutableIntStateOf(3) }
    var category by remember { mutableStateOf("All") }
    var availabilityFilter by remember { mutableStateOf("all") }
    var showAvailabilityFilters by remember { mutableStateOf(false) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var exploreQuery by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var location by remember { mutableStateOf<Location?>(null) }
    var locationBusy by remember { mutableStateOf(false) }
    var pendingNearbySearch by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var repairProviders by remember { mutableStateOf<List<NearbyRepairProvider>>(emptyList()) }
    var listings by remember { mutableStateOf<List<NeighborhoodListing>>(emptyList()) }
    var myListings by remember { mutableStateOf<List<NeighborhoodListing>>(emptyList()) }
    var showMyListings by remember { mutableStateOf(false) }
    var authPurpose by remember { mutableStateOf("post") }
    var session by remember { mutableStateOf<MarketplaceSession?>(null) }
    var showPhoneDialog by remember { mutableStateOf(false) }
    var showOtpDialog by remember { mutableStateOf(false) }
    var phoneDraft by remember { mutableStateOf("+91") }
    var otpDraft by remember { mutableStateOf("") }
    var authBusy by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showProviderDialog by remember { mutableStateOf(false) }
    var pendingProviderDialog by remember { mutableStateOf(false) }
    var contactBusyId by remember { mutableStateOf<String?>(null) }
    var pendingContactId by remember { mutableStateOf<String?>(null) }
    var reportTarget by remember { mutableStateOf<NeighborhoodListing?>(null) }
    var providerReportTarget by remember { mutableStateOf<NearbyRepairProvider?>(null) }
    var providerReportReason by remember { mutableStateOf("other") }
    var providerReportDetails by remember { mutableStateOf("") }
    var reportReason by remember { mutableStateOf("other") }
    var reportDetails by remember { mutableStateOf("") }
    var selectedProvider by remember { mutableStateOf<NearbyRepairProvider?>(null) }
    var providerRates by remember { mutableStateOf<List<ProviderRateCard>>(emptyList()) }
    var providerReviews by remember { mutableStateOf<List<ProviderCommunityReview>>(emptyList()) }
    var showProviderDetails by remember { mutableStateOf(false) }
    var providerDetailsBusy by remember { mutableStateOf(false) }
    var reviewRating by remember { mutableIntStateOf(5) }
    var reviewDraft by remember { mutableStateOf("") }

    fun openGoogleMapsNearbySearch(current: Location, selectedSection: String) {
        val searchTerm = when (selectedSection) {
            "repair" -> if (category == "All") "electrician OR plumber OR carpenter OR repair service"
                else category
            "explore" -> (category.takeIf { it != "All" } ?: exploreQuery).trim()
            "resale" -> when (category) {
                "Furniture" -> "furniture stores, new furniture shops, second hand furniture shops, used furniture stores"
                "Kids items" -> "baby stores, kids stores, second hand baby shops, used kids items stores"
                "Electronics" -> "electronics stores, new electronics shops, used electronics shops, refurbished electronics stores"
                "Mobile & Accessories" -> "mobile phone stores, new mobile shops, used mobile phone shops, second hand mobile stores"
                "Home Appliances" -> "home appliance stores, new appliance shops, second hand appliance shops, used appliances stores"
                "Books & Stationery" -> "book shops, stationery shops, new books stores, used book shops, second hand book stores"
                "Home & Kitchen" -> "home goods stores, kitchenware shops, new home and kitchen products, second hand home goods shops"
                "Clothing" -> "clothing stores, fashion shops, thrift stores, second hand clothing shops"
                "Groceries" -> "grocery stores, supermarkets, local grocery shops, wholesale grocery shops"
                "Sports & Hobby" -> "sports shops, hobby stores, new sports equipment shops, second hand sports shops"
                "Tools & Equipment" -> "hardware stores, tool shops, new tools and equipment, used tools shops"
                "Vehicles & Parts" -> "vehicle dealers, new vehicle showrooms, used vehicle dealers, auto parts shops"
                else -> "shops selling new and second hand goods, retail stores, thrift stores, used goods stores, resale shops"
            }
            else -> "local businesses and services"
        }
        if (searchTerm.isBlank()) return
        val query = "$searchTerm near ${current.latitude},${current.longitude} within ${radius} km"
        val mapsUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query))
        val mapsIntent = Intent(Intent.ACTION_VIEW, mapsUri)
        runCatching { context.startActivity(mapsIntent) }
            .onFailure {
                message = if (hindi) "Google Maps खोलने में समस्या हुई। कृपया Google Maps इंस्टॉल या अपडेट करें।"
                    else "Couldn't open Google Maps. Please install or update Google Maps."
            }
    }

    fun openProviderDirections(provider: NearbyRepairProvider) {
        val destination = listOf(provider.businessName, provider.area, provider.city)
            .filter { it.isNotBlank() }.joinToString(", ")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(destination)))
        runCatching { context.startActivity(intent) }
            .onFailure {
                message = if (hindi) "दिशा-निर्देश खोलने के लिए कोई मैप ऐप उपलब्ध नहीं है।"
                    else "No map app is available to open directions."
            }
    }

    fun startProviderReport(provider: NearbyRepairProvider) {
        if (session == null) {
            authPurpose = "report_provider"
            message = if (hindi) "स्थानीय प्रदाता की रिपोर्ट करने के लिए मोबाइल OTP से साइन इन करें।"
                else "Sign in with phone OTP to report a local provider."
            showPhoneDialog = true
        } else {
            providerReportTarget = provider
        }
    }

    fun loadProviderDetails(provider: NearbyRepairProvider) {
        selectedProvider = provider
        showProviderDetails = true
        providerDetailsBusy = true
        providerRates = emptyList()
        providerReviews = emptyList()
        scope.launch {
            val ratesResult = runCatching { api.getProviderRates(provider.id) }
            val reviewsResult = runCatching { api.getProviderReviews(provider.id) }
            ratesResult.onSuccess { providerRates = it }
            reviewsResult.onSuccess { providerReviews = it }
            if (ratesResult.isFailure || reviewsResult.isFailure) {
                message = if (hindi) "दर या समीक्षाएँ लोड नहीं हो सकीं। कृपया फिर कोशिश करें।"
                    else "Rates or reviews could not be loaded. Please try again."
            }
            providerDetailsBusy = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            readCurrentLocation(context, onLocation = { location = it; locationBusy = false; message = null; if (pendingProviderDialog) { pendingProviderDialog = false; showProviderDialog = true } },
                onFailure = { locationBusy = false; pendingNearbySearch = false; message = it })
        } else {
            locationBusy = false
            pendingNearbySearch = false
            message = if (hindi) "आसपास खोजने के लिए लोकेशन अनुमति आवश्यक है। आप बाद में फिर कोशिश कर सकते हैं।"
                else "Location permission is needed for nearby results. You can try again whenever you like."
        }
    }

    fun requestLocation() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            locationBusy = true
            readCurrentLocation(context, onLocation = { location = it; locationBusy = false; message = null; if (pendingProviderDialog) { pendingProviderDialog = false; showProviderDialog = true } },
                onFailure = { locationBusy = false; pendingNearbySearch = false; message = it })
        } else {
            locationBusy = true
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
        }
    }

    fun loadMyListings() {
        val current = session ?: return
        loading = true
        scope.launch {
            runCatching { api.listMyNeighborhoodListings(current) }
                .onSuccess { myListings = it; showMyListings = true; message = null }
                .onFailure { message = it.message ?: "Unable to load your listings." }
            loading = false
        }
    }

    fun loadNearby() {
        val current = location
        val selectedSection = section
        showMyListings = false
        if (selectedSection == "explore" && category == "All" && exploreQuery.isBlank()) {
            message = if (hindi) "कोई दुकान श्रेणी चुनें या खोज का नाम लिखें।" else "Choose a shop category or enter a search term."
            return
        }
        if (current == null) {
            // Request an app location fix from Search and resume once it is available.
            pendingNearbySearch = true
            requestLocation()
            return
        }
        // Free Google Maps hand-off ensures users can discover existing public businesses
        // even when DailySathi has no registered providers yet. Native Places results can
        // be layered into these in-app results when a restricted Places key is configured.
        // Open Google Maps for all discovery sections, including resale shops.
        // DailySathi community listings continue loading independently below.
        openGoogleMapsNearbySearch(current, selectedSection)
        loading = true
        message = null
        scope.launch {
            runCatching {
                when (selectedSection) {
                    "repair" -> {
                        repairProviders = api.listNearbyRepairProviders(current.latitude, current.longitude, radius.toDouble(),
                            category.takeIf { it != "All" })
                        listings = emptyList()
                    }
                    "resale" -> {
                        listings = api.listNearbyListings(current.latitude, current.longitude, radius.toDouble(),
                            category.takeIf { it != "All" })
                        repairProviders = emptyList()
                    }
                    else -> {
                        // Unified native discovery: query approved local providers and active
                        // neighbourhood goods listings from the same bounded radius.
                        val providers = api.listNearbyRepairProviders(current.latitude, current.longitude, radius.toDouble())
                        val goods = api.listNearbyListings(current.latitude, current.longitude, radius.toDouble())
                        repairProviders = providers
                        listings = goods
                    }
                }
            }.onSuccess {
                val query = (category.takeIf { it != "All" } ?: exploreQuery).trim()
                if (selectedSection == "explore" && query.isNotBlank()) {
                    val providerMatches = repairProviders.filter {
                        matchesDiscoveryQuery(query, listOf(
                            it.businessName, it.category, it.area, it.city, it.description,
                            it.availabilityStatus, it.openingHours, it.rentalTerms
                        ))
                    }
                    val listingMatches = listings.filter {
                        matchesDiscoveryQuery(query, listOf(it.title, it.description, it.category, it.area, it.city, it.listingType))
                    }
                    if (providerMatches.isEmpty() && listingMatches.isEmpty()) {
                        message = if (hindi) "इस दायरे में इस खोज से मेल खाने वाले परिणाम नहीं मिले।"
                            else "No matching local results found in this radius."
                    }
                } else if (repairProviders.isEmpty() && listings.isEmpty()) {
                    message = if (hindi) "इस दायरे में अभी कोई लिस्टिंग नहीं मिली।"
                        else "No listings found in this radius yet."
                }
            }.onFailure {
                message = it.message ?: if (hindi) "डेटा लोड नहीं हो सका।" else "Unable to load marketplace results."
            }
            loading = false
        }
    }

    LaunchedEffect(location) {
        if (location != null && pendingNearbySearch && !locationBusy) {
            pendingNearbySearch = false
            loadNearby()
        }
    }

    if (showCategorySheet) {
        val options = when (section) {
            "repair" -> listOf("All", "Electrician", "Plumber", "Mason", "Carpenter", "Painter", "AC repair",
                "Appliance repair", "Mechanic", "Mobile repair", "Computer repair", "Cleaning service",
                "Pest control", "Gardener", "Tutor", "Cook", "Babysitter", "Elder care",
                "Delivery service", "Tailor", "Beauty & Salon", "Photographer", "Event services",
                "Local shop", "Grocery shop", "Pharmacy", "Hardware store", "Mobile shop",
                "Restaurant", "Tool rental", "Equipment rental", "Vehicle rental", "Other")
            "explore" -> listOf("All", "Grocery & Supermarket", "Mobile Phones & Accessories", "Electronics",
                "Clothing & Fashion", "Footwear", "Furniture", "Home Appliances", "Hardware & Tools",
                "Building Materials", "Books & Stationery", "Pharmacy", "Beauty & Cosmetics",
                "Sports & Fitness", "Toys & Kids", "Automobile Parts", "Computer & IT",
                "Jewellery", "Gift & General Stores", "Restaurants & Cafes", "Other Shops") + resaleCategories
            else -> listOf("All") + resaleCategories
        }
        ModalBottomSheet(onDismissRequest = { showCategorySheet = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text(if (hindi) "श्रेणी चुनें" else "Choose a category",
                    style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(12.dp))
                options.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { option ->
                            val label = if (option == "All") {
                                if (hindi) "सभी" else "All"
                            } else if (section == "repair") categoryLabel(option, hindi)
                                else if (section == "explore") option else resaleCategoryLabel(option, hindi)
                            FilterChip(selected = category == option,
                                onClick = { category = option; showCategorySheet = false },
                                label = { Text(label) }, modifier = Modifier.weight(1f))
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    Column(modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Text(when (section) {
            "repair" -> if (hindi) "मरम्मत और स्थानीय सेवाएँ" else "Repair & local services"
            "resale" -> if (hindi) "आस-पास खरीदें और बेचें" else "Buy & sell nearby"
            else -> if (hindi) "आस-पास का मार्केटप्लेस" else "Neighbourhood marketplace"
        }, color = MaterialTheme.colorScheme.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(when (section) {
            "repair" -> if (hindi) "अपने क्षेत्र के भरोसेमंद कारीगर और सेवा प्रदाता खोजें।"
                else "Find local professionals for everyday repairs and services."
            "resale" -> if (hindi) "पड़ोस में इस्तेमाल किया हुआ सामान खरीदें या बेचें।"
                else "Discover pre-owned items or list something to sell in your neighbourhood."
            else -> if (hindi) "स्थानीय दुकानें, सेवाएँ और पड़ोस की लिस्टिंग खोजें।"
                else "Discover local shops, services and neighbourhood listings."
        }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        Spacer(Modifier.height(4.dp))
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp), tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, tint = MaterialTheme.colorScheme.secondary, contentDescription = null)
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(if (hindi) "आपके आसपास" else "Around you", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        Text(if (location == null) {
                            if (hindi) "लोकेशन केवल खोज के समय उपयोग होगी" else "Location is used only when you search"
                        } else {
                            if (hindi) "लोकेशन उपलब्ध" else "Location ready"
                        }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = { requestLocation() }, enabled = !locationBusy) {
                        Text(if (locationBusy) (if (hindi) "प्राप्त हो रहा..." else "Getting...")
                            else if (hindi) "लोकेशन लें" else "Use location")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (hindi) "दायरा" else "Radius", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Spacer(Modifier.width(8.dp))
                    listOf(2, 3, 5, 10).forEach { km ->
                        FilterChip(selected = radius == km, onClick = { radius = km },
                            label = { Text("$km km") }, modifier = Modifier.padding(end = 4.dp))
                    }
                }
                if (section == "repair" || section == "resale" || section == "explore") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (hindi) "श्रेणी" else "Category", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Text(if (category == "All") {
                                if (hindi) "सभी श्रेणियाँ" else "All categories"
                            } else if (section == "repair") categoryLabel(category, hindi)
                                else if (section == "explore") category else resaleCategoryLabel(category, hindi),
                                color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(onClick = { showCategorySheet = true }) {
                            Icon(Icons.Default.Tune, contentDescription = null)
                            Spacer(Modifier.width(5.dp))
                            Text(if (hindi) "बदलें" else "Change")
                        }
                    }
                }
                if (section == "repair") {
                    TextButton(onClick = { showAvailabilityFilters = !showAvailabilityFilters },
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (hindi) "उपलब्धता फ़िल्टर" else "Availability filters")
                        Spacer(Modifier.width(4.dp))
                        Icon(if (showAvailabilityFilters) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    if (showAvailabilityFilters) {
                        Row(Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("all", "available_now", "available_today", "busy", "closed").forEach { value ->
                                FilterChip(selected = availabilityFilter == value,
                                    onClick = { availabilityFilter = value },
                                    label = { Text(if (value == "all") {
                                        if (hindi) "सभी" else "Any"
                                    } else availabilityLabel(value, hindi)) })
                            }
                        }
                    }
                }
                Button(onClick = { loadNearby() }, enabled = !loading && !locationBusy,
                    modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (loading) (if (hindi) "खोज रहे हैं..." else "Searching...")
                        else if (hindi) "आसपास खोजें" else "Search nearby")
                }
            }
        }
        if (section == "resale") {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = {
                    authPurpose = "post"
                    if (session == null) showPhoneDialog = true else showCreateDialog = true
                }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (hindi) "वस्तु पोस्ट करें" else "Post item")
                }
                OutlinedButton(onClick = {
                    authPurpose = "my"
                    if (session == null) showPhoneDialog = true else loadMyListings()
                }, modifier = Modifier.weight(1f), enabled = !loading) {
                    Icon(Icons.Default.Inventory2, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (hindi) "मेरी लिस्टिंग" else "My listings")
                }
            }
        }
        message?.let {
            Surface(color = Color(0xFFFFF7E8), shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text(it, color = Color(0xFF8A4B08), fontSize = 12.sp, modifier = Modifier.padding(12.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        if (section == "explore") {
            val query = (category.takeIf { it != "All" } ?: exploreQuery).trim()
            val matchingProviders = repairProviders.filter { provider ->
                (query.isBlank() || matchesDiscoveryQuery(query, listOf(
                    provider.businessName, provider.category, provider.area, provider.city,
                    provider.description, provider.rentalTerms, provider.openingHours
                ))) && (availabilityFilter == "all" || provider.availabilityStatus == availabilityFilter)
            }
            val matchingListings = listings.filter { item ->
                query.isBlank() || matchesDiscoveryQuery(query, listOf(item.title, item.description, item.category, item.area, item.city, item.listingType))
            }
            Text(if (hindi) "स्थानीय सेवाएँ और दुकानें" else "Local services and shops",
                color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            if (matchingProviders.isEmpty() && matchingListings.isEmpty() && !loading) {
                Text(if (hindi) "खोज शुरू करने पर आसपास के परिणाम यहाँ दिखेंगे।" else "Run a search to see nearby results here.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(matchingProviders, key = { "provider-" + it.id }) { provider ->
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(provider.businessName, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                                if (provider.verificationLevel != "unverified") {
                                    AssistChip(onClick = {}, label = { Text(verificationLabel(provider.verificationLevel, hindi)) },
                                        leadingIcon = { Icon(Icons.Default.Verified, contentDescription = null) })
                                }
                            }
                            Text(categoryLabel(provider.category, hindi) + " · " + provider.area + ", " + provider.city,
                                color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp)
                            Text(String.format(java.util.Locale.US, "%.1f km away", provider.distanceKm),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Text(availabilityLabel(provider.availabilityStatus, hindi),
                                color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            if (provider.openingHours.isNotBlank()) Text(
                                (if (hindi) "समय: " else "Hours: ") + provider.openingHours,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            if (provider.description.isNotBlank()) Text(provider.description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            if (provider.rentalTerms.isNotBlank()) Text(
                                (if (hindi) "किराये की शर्तें: " else "Rental terms: ") + provider.rentalTerms,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { loadProviderDetails(provider) },
                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                                    Text(if (hindi) "प्रोफ़ाइल और समीक्षाएँ" else "Profile & reviews")
                                }
                                TextButton(onClick = { startProviderReport(provider) },
                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                                    Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (hindi) "रिपोर्ट" else "Report")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + provider.phone))) },
                                    modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Call, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (hindi) "कॉल" else "Call")
                                }
                                OutlinedButton(onClick = {
                                    val digits = provider.phone.filter { it.isDigit() }
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits")))
                                }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Chat, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("WhatsApp")
                                }
                                OutlinedButton(onClick = { openProviderDirections(provider) },
                                    modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Directions, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (hindi) "रास्ता" else "Directions")
                                }
                            }
                        }
                    }
                }
                if (matchingListings.isNotEmpty()) {
                    item {
                        Text(if (hindi) "आसपास का सामान" else "Nearby goods",
                            color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 5.dp))
                    }
                }
                items(matchingListings, key = { "listing-" + it.id }) { item ->
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.title, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                                Surface(color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(12.dp)) {
                                    Text(when (item.listingType) {
                                        "free" -> if (hindi) "मुफ़्त" else "Free"
                                        "swap" -> if (hindi) "बदलें" else "Swap"
                                        else -> "₹" + item.priceInr.toLong()
                                    }, color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
                                }
                            }
                            Text(resaleCategoryLabel(item.category, hindi) + " · " + item.area + ", " + item.city,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text(String.format(java.util.Locale.US, "%.1f km", item.distanceKm),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            if (item.description.isNotBlank()) Text(item.description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Button(onClick = {
                                if (session == null) { pendingContactId = item.id; authPurpose = "contact"; showPhoneDialog = true }
                                else {
                                    contactBusyId = item.id
                                    scope.launch {
                                        runCatching { api.getNeighborhoodListingContact(session!!, item.id) }
                                            .onSuccess { phone -> context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
                                            .onFailure { message = it.message ?: "Unable to retrieve seller contact." }
                                        contactBusyId = null
                                    }
                                }
                            }, modifier = Modifier.fillMaxWidth(), enabled = contactBusyId != item.id) {
                                Icon(Icons.Default.Call, contentDescription = null)
                                Spacer(Modifier.width(5.dp))
                                Text(if (contactBusyId == item.id) (if (hindi) "प्रतीक्षा..." else "Please wait")
                                    else if (hindi) "विक्रेता से संपर्क" else "Contact seller")
                            }
                        }
                    }
                }
            }
        } else if (section == "repair") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(if (hindi) "स्थानीय सेवा प्रदाता" else "Local service providers",
                    color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    authPurpose = "provider"
                    if (session == null) showPhoneDialog = true
                    else if (location == null) {
                        pendingProviderDialog = true
                        requestLocation()
                    } else showProviderDialog = true
                }) {
                    Icon(Icons.Default.AddBusiness, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (hindi) "प्रदाता बनें" else "Register")
                }
            }
            val visibleProviders = repairProviders.filter { availabilityFilter == "all" || it.availabilityStatus == availabilityFilter }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (visibleProviders.isEmpty() && !loading) {
                    item {
                        Surface(color = Color(0xFFF3F7F8), shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth().padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Icon(Icons.Default.Handyman, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(34.dp))
                                Text(if (hindi) "अभी कोई सेवा प्रदाता नहीं मिला" else "No service providers found yet",
                                    color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                                Text(if (hindi) "लोकेशन प्राप्त करके आसपास खोजें, या अपने व्यवसाय को सूचीबद्ध करें।"
                                    else "Use your location to search nearby, or register your local service.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                OutlinedButton(onClick = {
                                    authPurpose = "provider"
                                    if (session == null) showPhoneDialog = true
                                    else if (location == null) { pendingProviderDialog = true; requestLocation() }
                                    else showProviderDialog = true
                                }) { Text(if (hindi) "सेवा प्रदाता बनें" else "Register as a provider") }
                            }
                        }
                    }
                }
                items(visibleProviders, key = { it.id }) { provider ->
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(provider.businessName, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                                if (provider.verificationLevel != "unverified") {
                                    AssistChip(onClick = {}, label = { Text(verificationLabel(provider.verificationLevel, hindi)) },
                                        leadingIcon = { Icon(Icons.Default.Verified, contentDescription = null) })
                                }
                            }
                            Text(categoryLabel(provider.category, hindi) + " · " + provider.area + ", " + provider.city,
                                color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp)
                            Text(String.format(java.util.Locale.US, "%.1f km · ★ %.1f (%d)",
                                provider.distanceKm, provider.averageRating, provider.reviewCount),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text(availabilityLabel(provider.availabilityStatus, hindi),
                                color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            if (provider.openingHours.isNotBlank()) Text(
                                (if (hindi) "समय: " else "Hours: ") + provider.openingHours,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            if (provider.description.isNotBlank()) Text(provider.description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            if (provider.rentalTerms.isNotBlank()) Text(
                                (if (hindi) "किराये की शर्तें: " else "Rental terms: ") + provider.rentalTerms,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = { loadProviderDetails(provider) },
                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(if (hindi) "दरें और समीक्षाएँ" else "Rates & reviews")
                                }
                                TextButton(onClick = { startProviderReport(provider) },
                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                                    Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (hindi) "रिपोर्ट" else "Report")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + provider.phone))) },
                                    modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Call, contentDescription = null); Spacer(Modifier.width(4.dp))
                                    Text(if (hindi) "कॉल" else "Call")
                                }
                                OutlinedButton(onClick = {
                                    val digits = provider.phone.filter { it.isDigit() }
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits")))
                                }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Chat, contentDescription = null); Spacer(Modifier.width(4.dp))
                                    Text("WhatsApp")
                                }
                                OutlinedButton(onClick = { openProviderDirections(provider) },
                                    modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Directions, contentDescription = null); Spacer(Modifier.width(4.dp))
                                    Text(if (hindi) "रास्ता" else "Directions")
                                }
                            }
                        }
                    }
                }
            }
        } else if (section == "resale") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(if (showMyListings) { if (hindi) "मेरी पोस्ट" else "My posts" } else { if (hindi) "आसपास की लिस्टिंग" else "Nearby listings" },
                    color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (showMyListings) TextButton(onClick = { showMyListings = false }) {
                    Text(if (hindi) "आसपास देखें" else "Browse")
                }
            }
            val visibleListings = if (showMyListings) myListings else listings
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (visibleListings.isEmpty() && !loading) {
                    item {
                        Surface(color = Color(0xFFF3F7F8), shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth().padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Icon(Icons.Default.Storefront, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(34.dp))
                                Text(if (showMyListings) {
                                    if (hindi) "आपकी पोस्ट अभी यहाँ नहीं हैं" else "You have no listings yet"
                                } else {
                                    if (hindi) "अभी कोई सामान सूचीबद्ध नहीं है" else "No nearby items listed yet"
                                }, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                                Text(if (showMyListings) {
                                    if (hindi) "बिक्री के लिए कोई वस्तु पोस्ट करें।" else "Post an item when you are ready to sell."
                                } else {
                                    if (hindi) "यहाँ DailySathi उपयोगकर्ताओं की पोस्ट दिखती हैं। आसपास की सेकंड-हैंड दुकानों के लिए Google Maps खोजें।"
                                    else "This section shows items posted by DailySathi users. Search Google Maps for nearby second-hand shops."
                                }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                if (!showMyListings) {
                                    OutlinedButton(onClick = {
                                        val current = location
                                        if (current == null) requestLocation()
                                        else openGoogleMapsNearbySearch(current, "resale")
                                    }) {
                                        Icon(Icons.Default.Map, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (hindi) "Google Maps पर दुकानें खोजें" else "Find shops on Google Maps")
                                    }
                                    OutlinedButton(onClick = { loadNearby() }) {
                                        Text(if (hindi) "फिर से खोजें" else "Search again")
                                    }
                                }
                            }
                        }
                    }
                }
                items(visibleListings, key = { it.id }) { item ->
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.title, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                                Text(when (item.listingType) {
                                    "free" -> if (hindi) "मुफ़्त" else "Free"
                                    "swap" -> if (hindi) "बदलें" else "Swap"
                                    else -> "₹" + item.priceInr.toLong()
                                }, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                            }
                            Text(resaleCategoryLabel(item.category, hindi) + " · " + item.area + ", " + item.city,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text((if (hindi) "स्थिति: " else "Condition: ") + conditionLabel(item.itemCondition, hindi) +
                                " · " + String.format(java.util.Locale.US, "%.1f km", item.distanceKm),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            if (item.description.isNotBlank()) Text(item.description, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                            if (item.swapPreferences.isNotBlank()) Text((if (hindi) "बदलाव: " else "Swap for: ") + item.swapPreferences,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            if (showMyListings) {
                                Text((if (hindi) "स्थिति: " else "Status: ") + when(item.status) {
                                    "pending" -> if (hindi) "समीक्षा में" else "Under review"
                                    "active" -> if (hindi) "प्रकाशित" else "Published"
                                    "reserved" -> if (hindi) "आरक्षित" else "Reserved"
                                    "sold" -> if (hindi) "बिक गया" else "Sold"
                                    "rejected" -> if (hindi) "अस्वीकृत" else "Rejected"
                                    else -> item.status
                                }, color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                if (item.status == "active" || item.status == "reserved") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = {
                                            scope.launch {
                                                runCatching { api.updateNeighborhoodListingStatus(session!!, item.id, "reserved") }
                                                    .onSuccess { loadMyListings() }
                                                    .onFailure { message = it.message ?: "Unable to update listing." }
                                            }
                                        }, modifier = Modifier.weight(1f)) {
                                            Text(if (hindi) "आरक्षित करें" else "Reserve")
                                        }
                                        OutlinedButton(onClick = {
                                            scope.launch {
                                                runCatching { api.updateNeighborhoodListingStatus(session!!, item.id, "sold") }
                                                    .onSuccess { loadMyListings() }
                                                    .onFailure { message = it.message ?: "Unable to update listing." }
                                            }
                                        }, modifier = Modifier.weight(1f)) {
                                            Text(if (hindi) "बिक गया" else "Mark sold")
                                        }
                                    }
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        if (session == null) { pendingContactId = item.id; authPurpose = "contact"; showPhoneDialog = true }
                                        else {
                                            contactBusyId = item.id
                                            scope.launch {
                                                runCatching { api.getNeighborhoodListingContact(session!!, item.id) }
                                                    .onSuccess { phone -> context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
                                                    .onFailure { message = it.message ?: "Unable to retrieve seller contact." }
                                                contactBusyId = null
                                            }
                                        }
                                    }, modifier = Modifier.weight(1f), enabled = contactBusyId != item.id) {
                                        Icon(Icons.Default.Call, contentDescription = null); Spacer(Modifier.width(5.dp))
                                        Text(if (contactBusyId == item.id) (if (hindi) "प्रतीक्षा..." else "Please wait")
                                            else if (hindi) "विक्रेता से संपर्क" else "Contact seller")
                                    }
                                    OutlinedButton(onClick = {
                                        if (session == null) { reportTarget = item; authPurpose = "report"; showPhoneDialog = true }
                                        else reportTarget = item
                                    }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Flag, contentDescription = null); Spacer(Modifier.width(5.dp))
                                        Text(if (hindi) "रिपोर्ट" else "Report")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProviderDetails) {
        selectedProvider?.let { provider ->
            AlertDialog(
                onDismissRequest = { showProviderDetails = false },
                title = { Text(provider.businessName, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            categoryLabel(provider.category, hindi) + " · " + provider.area + ", " + provider.city,
                            color = MaterialTheme.colorScheme.secondary,
                            fontSize = 12.sp
                        )
                        Text(availabilityLabel(provider.availabilityStatus, hindi),
                            color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        if (provider.openingHours.isNotBlank()) Text(
                            (if (hindi) "खुलने का समय: " else "Opening hours: ") + provider.openingHours,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        if (provider.rentalTerms.isNotBlank()) Text(
                            (if (hindi) "किराये की शर्तें: " else "Rental terms: ") + provider.rentalTerms,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        if (provider.description.isNotBlank()) Text(provider.description,
                            color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                        Text(
                            String.format(java.util.Locale.US, "★ %.1f (%d)", provider.averageRating, provider.reviewCount),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                        HorizontalDivider()
                        Text(if (hindi) "अनुमानित सेवा दरें" else "Indicative service rates",
                            color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        if (providerDetailsBusy && providerRates.isEmpty() && providerReviews.isEmpty()) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        } else if (providerRates.isEmpty()) {
                            Text(
                                if (hindi) "अभी कोई दर सूची उपलब्ध नहीं है। काम शुरू करने से पहले सेवा प्रदाता से कीमत की पुष्टि करें।"
                                else "No rate card is available yet. Confirm the price with the provider before work begins.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp
                            )
                        } else {
                            providerRates.forEach { rate ->
                                Surface(color = Color(0xFFF3F6F8), shape = RoundedCornerShape(10.dp)) {
                                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(rate.serviceName, modifier = Modifier.weight(1f),
                                                color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                                            Text(
                                                if (rate.minRate == rate.maxRate) "₹${rate.minRate.toLong()}"
                                                else "₹${rate.minRate.toLong()}–₹${rate.maxRate.toLong()}",
                                                color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(rate.rateUnit, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                        if (rate.notes.isNotBlank()) Text(rate.notes, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        Text(if (hindi) "ग्राहक समीक्षाएँ" else "Community reviews",
                            color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        if (providerReviews.isEmpty()) {
                            Text(if (hindi) "अभी कोई समीक्षा नहीं है।" else "No reviews yet.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        } else {
                            providerReviews.forEach { review ->
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("★".repeat(review.rating.coerceIn(1, 5)),
                                        color = Color(0xFFB7791F), fontWeight = FontWeight.SemiBold)
                                    if (review.reviewText.isNotBlank()) Text(review.reviewText,
                                        color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                                    Text(review.createdAt.take(10), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                }
                            }
                        }
                        HorizontalDivider()
                        Text(if (hindi) "अपना अनुभव साझा करें" else "Share your experience",
                            color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        if (session == null) {
                            Text(if (hindi) "समीक्षा देने के लिए मोबाइल OTP से साइन इन करें।"
                                else "Sign in with phone OTP to submit a review.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                (1..5).forEach { rating ->
                                    FilterChip(
                                        selected = reviewRating == rating,
                                        onClick = { reviewRating = rating },
                                        modifier = Modifier.weight(1f),
                                        label = { Text("★$rating", fontSize = 10.sp) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = reviewDraft,
                                onValueChange = { reviewDraft = it.take(500) },
                                label = { Text(if (hindi) "समीक्षा (वैकल्पिक)" else "Review (optional)") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2
                            )
                        }
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (session == null) {
                            TextButton(onClick = {
                                authPurpose = "review"
                                showPhoneDialog = true
                            }) { Text(if (hindi) "साइन इन" else "Sign in") }
                        } else {
                            TextButton(enabled = !providerDetailsBusy, onClick = {
                                val current = session
                                if (current != null) {
                                    providerDetailsBusy = true
                                    scope.launch {
                                        runCatching {
                                            api.submitProviderReview(current, provider.id, reviewRating, reviewDraft.trim())
                                        }.onSuccess {
                                            reviewDraft = ""
                                            message = if (hindi) "आपकी समीक्षा सहेज दी गई।" else "Your review has been saved."
                                            runCatching { api.getProviderReviews(provider.id) }
                                                .onSuccess { providerReviews = it }
                                        }.onFailure {
                                            message = it.message ?: if (hindi) "समीक्षा सहेजी नहीं जा सकी।"
                                                else "Unable to save your review."
                                        }
                                        providerDetailsBusy = false
                                    }
                                }
                            }) { Text(if (providerDetailsBusy) "…" else if (hindi) "समीक्षा भेजें" else "Submit review") }
                        }
                        TextButton(onClick = { showProviderDetails = false }) {
                            Text(if (hindi) "बंद करें" else "Close")
                        }
                    }
                }
            )
        }
    }

    if (showPhoneDialog) {
        AlertDialog(
            onDismissRequest = { showPhoneDialog = false },
            title = { Text(if (hindi) "मोबाइल सत्यापन" else "Phone verification") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (hindi) "पोस्ट करने और विक्रेता से संपर्क करने के लिए OTP से साइन इन करें।"
                        else "Sign in with a one-time code to post an item or contact a seller.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    OutlinedTextField(value = phoneDraft, onValueChange = { phoneDraft = it.filter { c -> c.isDigit() || c == '+' }.take(16) },
                        label = { Text(if (hindi) "मोबाइल नंबर (+91 सहित)" else "Phone number (include +91)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = !authBusy && phoneDraft.count { it.isDigit() } in 10..15, onClick = {
                    authBusy = true
                    scope.launch {
                        runCatching { api.requestPhoneOtp(phoneDraft.trim()) }
                            .onSuccess { showPhoneDialog = false; showOtpDialog = true; message = if (hindi) "OTP भेजा गया है।" else "OTP sent." }
                            .onFailure { message = it.message ?: "Unable to send OTP." }
                        authBusy = false
                    }
                }) { Text(if (authBusy) "…" else if (hindi) "OTP भेजें" else "Send OTP") }
            },
            dismissButton = { TextButton(onClick = { showPhoneDialog = false }) { Text(if (hindi) "रद्द करें" else "Cancel") } }
        )
    }

    if (showOtpDialog) {
        AlertDialog(
            onDismissRequest = { showOtpDialog = false },
            title = { Text(if (hindi) "OTP दर्ज करें" else "Enter OTP") },
            text = {
                OutlinedTextField(value = otpDraft, onValueChange = { otpDraft = it.filter(Char::isDigit).take(8) },
                    label = { Text(if (hindi) "SMS कोड" else "SMS code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            },
            confirmButton = {
                TextButton(enabled = !authBusy && otpDraft.length >= 4, onClick = {
                    authBusy = true
                    scope.launch {
                        runCatching { api.verifyPhoneOtp(phoneDraft.trim(), otpDraft.trim()) }
                            .onSuccess {
                                session = it
                                showOtpDialog = false
                                otpDraft = ""
                                message = if (hindi) "मोबाइल सत्यापित। अब आप पोस्ट कर सकते हैं।" else "Phone verified. You can now post."
                                if (pendingContactId != null) {
                                    val listingId = pendingContactId!!
                                    pendingContactId = null
                                    runCatching { api.getNeighborhoodListingContact(it, listingId) }
                                        .onSuccess { phone -> context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
                                        .onFailure { message = it.message ?: "Unable to retrieve seller contact." }
                                } else if (authPurpose == "my") {
                                    loadMyListings()
                                } else if (authPurpose == "provider") {
                                    if (location == null) {
                                        pendingProviderDialog = true
                                        requestLocation()
                                    } else showProviderDialog = true
                                } else if (authPurpose == "post" && reportTarget == null) {
                                    showCreateDialog = true
                                }
                            }
                            .onFailure { message = it.message ?: "OTP verification failed." }
                        authBusy = false
                    }
                }) { Text(if (authBusy) "…" else if (hindi) "सत्यापित करें" else "Verify") }
            },
            dismissButton = { TextButton(onClick = { showOtpDialog = false }) { Text(if (hindi) "बंद करें" else "Close") } }
        )
    }

    if (showProviderDialog) {
        ProviderRegistrationDialog(hindi, session?.phone.orEmpty(), onDismiss = { showProviderDialog = false }) { business, service, contactName, cityName, neighbourhood, details, availability, hours, rentalTerms ->
            val currentSession = session
            val currentLocation = location
            if (currentSession == null || currentLocation == null) {
                message = if (hindi) "पंजीकरण के लिए मोबाइल सत्यापन और लोकेशन आवश्यक है।"
                    else "Phone verification and location are required to register."
            } else {
                showProviderDialog = false
                loading = true
                scope.launch {
                    runCatching {
                        api.submitVerifiedProvider(currentSession, business, service, contactName, cityName,
                            neighbourhood, details, currentLocation.latitude, currentLocation.longitude,
                            availability, hours, rentalTerms)
                    }.onSuccess {
                        message = if (hindi) "आवेदन समीक्षा के लिए भेज दिया गया है। स्वीकृति के बाद आप आसपास दिखाई देंगे।"
                            else "Your application was submitted for review. You will appear in nearby results after approval."
                    }.onFailure {
                        message = it.message ?: "Unable to submit provider application."
                    }
                    loading = false
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateNeighborhoodListingDialog(hindi, session?.phone.orEmpty(), onDismiss = { showCreateDialog = false }) { title, description, cat, type, condition, price, swap, phone, town, neighbourhood ->
            val current = location
            if (current == null) {
                message = if (hindi) "पोस्ट करने से पहले लोकेशन प्राप्त करें।" else "Get your location before posting."
            } else {
                showCreateDialog = false
                loading = true
                scope.launch {
                    runCatching {
                        api.createNeighborhoodListing(session!!, title, description, cat, type, condition,
                            price, swap, phone, town, neighbourhood, current.latitude, current.longitude)
                    }.onSuccess {
                        message = if (hindi) "आपकी लिस्टिंग समीक्षा के लिए भेजी गई है। स्वीकृति के बाद दिखाई देगी।"
                            else "Your listing was submitted for review and will appear after approval."
                        showMyListings = true
                        loadMyListings()
                    }
                        .onFailure { message = it.message ?: "Unable to create listing." }
                    loading = false
                }
            }
        }
    }

    if (session != null) providerReportTarget?.let { provider ->
        AlertDialog(
            onDismissRequest = { providerReportTarget = null },
            title = { Text(if (hindi) "स्थानीय प्रदाता की रिपोर्ट करें" else "Report local provider") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(provider.businessName, fontWeight = FontWeight.SemiBold)
                    listOf("spam", "fraud", "unsafe", "misleading", "other").forEach { value ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = providerReportReason == value,
                                onClick = { providerReportReason = value })
                            Text(when (value) {
                                "spam" -> if (hindi) "स्पैम" else "Spam"
                                "fraud" -> if (hindi) "धोखाधड़ी" else "Fraud"
                                "unsafe" -> if (hindi) "असुरक्षित" else "Unsafe"
                                "misleading" -> if (hindi) "भ्रामक जानकारी" else "Misleading information"
                                else -> if (hindi) "अन्य" else "Other"
                            })
                        }
                    }
                    OutlinedTextField(providerReportDetails,
                        { providerReportDetails = it.take(500) },
                        label = { Text(if (hindi) "विवरण (वैकल्पिक)" else "Details (optional)") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val current = session
                    if (current != null) {
                        val target = providerReportTarget
                        providerReportTarget = null
                        if (target != null) scope.launch {
                            runCatching {
                                api.reportServiceProvider(current, target.id, providerReportReason, providerReportDetails)
                            }.onSuccess {
                                message = if (hindi) "रिपोर्ट भेज दी गई। धन्यवाद।" else "Report submitted. Thank you."
                            }.onFailure {
                                message = it.message ?: if (hindi) "रिपोर्ट नहीं भेजी जा सकी।" else "Unable to submit report."
                            }
                            providerReportDetails = ""
                            providerReportReason = "other"
                        }
                    }
                }) { Text(if (hindi) "रिपोर्ट भेजें" else "Submit report") }
            },
            dismissButton = {
                TextButton(onClick = { providerReportTarget = null }) {
                    Text(if (hindi) "रद्द करें" else "Cancel")
                }
            }
        )
    }

    if (session != null) reportTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            title = { Text(if (hindi) "लिस्टिंग रिपोर्ट करें" else "Report listing") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.title, fontWeight = FontWeight.SemiBold)
                    listOf("spam", "fraud", "unsafe", "prohibited", "other").forEach { value ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = reportReason == value, onClick = { reportReason = value })
                            Text(when(value) {
                                "spam" -> if (hindi) "स्पैम" else "Spam"
                                "fraud" -> if (hindi) "धोखाधड़ी" else "Fraud"
                                "unsafe" -> if (hindi) "असुरक्षित" else "Unsafe"
                                "prohibited" -> if (hindi) "प्रतिबंधित वस्तु" else "Prohibited item"
                                else -> if (hindi) "अन्य" else "Other"
                            })
                        }
                    }
                    OutlinedTextField(value = reportDetails, onValueChange = { reportDetails = it.take(500) },
                        label = { Text(if (hindi) "विवरण (वैकल्पिक)" else "Details (optional)") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val current = session
                    if (current == null) { reportTarget = null; showPhoneDialog = true }
                    else {
                        val target = reportTarget!!
                        reportTarget = null
                        scope.launch {
                            runCatching { api.reportNeighborhoodListing(current, target.id, reportReason, reportDetails) }
                                .onSuccess { message = if (hindi) "रिपोर्ट भेज दी गई।" else "Report submitted." }
                                .onFailure { message = it.message ?: "Unable to submit report." }
                            reportDetails = ""
                            reportReason = "other"
                        }
                    }
                }) { Text(if (hindi) "रिपोर्ट भेजें" else "Submit report") }
            },
            dismissButton = { TextButton(onClick = { reportTarget = null }) { Text(if (hindi) "रद्द करें" else "Cancel") } }
        )
    }
}

@Composable
private fun CreateNeighborhoodListingDialog(
    hindi: Boolean, verifiedPhone: String, onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Double, String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(resaleCategories.first()) }
    var type by remember { mutableStateOf("sale") }
    var condition by remember { mutableStateOf("good") }
    var price by remember { mutableStateOf("") }
    var swap by remember { mutableStateOf("") }
    var phone by remember(verifiedPhone) { mutableStateOf(verifiedPhone) }
    var city by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (hindi) "नई लिस्टिंग" else "Create listing") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it.take(100) },
                    label = { Text(if (hindi) "वस्तु का नाम" else "Item title") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it.take(1000) },
                    label = { Text(if (hindi) "विवरण" else "Description") }, minLines = 2)
                Text(if (hindi) "श्रेणी" else "Category", fontWeight = FontWeight.SemiBold)
                resaleCategories.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = category == item, onClick = { category = item })
                        Text(item, fontSize = 13.sp)
                    }
                }
                Text(if (hindi) "वस्तु नई है या पुरानी?" else "Is this item new or pre-owned?", fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("new", "like_new", "good", "fair").forEach { item ->
                        FilterChip(selected = condition == item, onClick = { condition = item },
                            label = { Text(conditionLabel(item, hindi)) })
                    }
                }
                Text(if (hindi) "लिस्टिंग का प्रकार" else "Listing type", fontWeight = FontWeight.SemiBold)
                Row {
                    listOf("sale", "swap", "free").forEach { item ->
                        FilterChip(selected = type == item, onClick = { type = item },
                            label = { Text(when(item) { "sale" -> if (hindi) "बेचें" else "Sale"; "swap" -> if (hindi) "बदलें" else "Swap"; else -> if (hindi) "मुफ़्त" else "Free" }) },
                            modifier = Modifier.padding(end = 4.dp))
                    }
                }
                if (type == "sale") OutlinedTextField(value = price, onValueChange = { price = it.filter { c -> c.isDigit() || c == '.' }.take(10) },
                    label = { Text(if (hindi) "कीमत (₹)" else "Price (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                if (type == "swap") OutlinedTextField(value = swap, onValueChange = { swap = it.take(300) },
                    label = { Text(if (hindi) "किससे बदलना चाहेंगे?" else "What would you swap for?") })
                OutlinedTextField(value = phone, onValueChange = { },
                    label = { Text(if (hindi) "सत्यापित संपर्क नंबर" else "Verified contact number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true,
                    enabled = false)
                Text(if (hindi) "लिस्टिंग पर यही OTP-सत्यापित नंबर दिखाया जाएगा।"
                    else "This OTP-verified number will be used for seller contact.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                OutlinedTextField(value = city, onValueChange = { city = it.take(80) },
                    label = { Text(if (hindi) "शहर" else "City") }, singleLine = true)
                OutlinedTextField(value = area, onValueChange = { area = it.take(100) },
                    label = { Text(if (hindi) "इलाका / कॉलोनी" else "Area / neighbourhood") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(enabled = title.trim().length >= 3 && phone.count { it.isDigit() } in 10..15 &&
                city.trim().length >= 2 && area.trim().length >= 2 &&
                (type != "sale" || (price.toDoubleOrNull() ?: -1.0) >= 0),
                onClick = { onSave(title, description, category, type, condition, price.toDoubleOrNull() ?: 0.0, swap, phone, city, area) }) {
                Text(if (hindi) "समीक्षा के लिए भेजें" else "Submit for review")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (hindi) "रद्द करें" else "Cancel") } }
    )
}

private fun categoryLabel(value: String, hindi: Boolean): String = if (!hindi) value else when(value) {
    "All" -> "सभी"
    "Electrician" -> "इलेक्ट्रीशियन"
    "Plumber" -> "प्लंबर"
    "Mason" -> "मिस्त्री"
    "Carpenter" -> "बढ़ई"
    "AC repair" -> "AC मरम्मत"
    "Driver" -> "ड्राइवर"
    "Mechanic" -> "मैकेनिक"
    "Mobile repair" -> "मोबाइल मरम्मत"
    "Computer repair" -> "कंप्यूटर मरम्मत"
    "Cleaning service" -> "सफाई सेवा"
    "Pest control" -> "कीट नियंत्रण"
    "Gardener" -> "माली"
    "Tutor" -> "ट्यूटर"
    "Cook" -> "रसोइया"
    "Babysitter" -> "बच्चों की देखभाल"
    "Elder care" -> "बुज़ुर्गों की देखभाल"
    "Delivery service" -> "डिलीवरी सेवा"
    "Tailor" -> "दर्जी"
    "Beauty & Salon" -> "ब्यूटी और सैलून"
    "Photographer" -> "फ़ोटोग्राफ़र"
    "Event services" -> "कार्यक्रम सेवाएँ"
    "Local shop" -> "स्थानीय दुकान"
    "Grocery shop" -> "किराना दुकान"
    "Pharmacy" -> "मेडिकल स्टोर"
    "Hardware store" -> "हार्डवेयर दुकान"
    "Mobile shop" -> "मोबाइल दुकान"
    "Restaurant" -> "रेस्टोरेंट"
    "Tool rental" -> "औज़ार किराया"
    "Equipment rental" -> "उपकरण किराया"
    "Vehicle rental" -> "वाहन किराया"
    "Other" -> "अन्य"
    else -> value
}

private fun availabilityLabel(value: String, hindi: Boolean): String = if (!hindi) when (value) {
    "available_now" -> "Available now"
    "available_today" -> "Available today"
    "busy" -> "Busy"
    "closed" -> "Closed"
    else -> "Availability not set"
} else when (value) {
    "available_now" -> "अभी उपलब्ध"
    "available_today" -> "आज उपलब्ध"
    "busy" -> "व्यस्त"
    "closed" -> "बंद"
    else -> "उपलब्धता नहीं बताई"
}

private fun verificationLabel(value: String, hindi: Boolean): String = if (!hindi) when(value) {
    "phone_verified" -> "Phone verified"
    "document_verified" -> "Documents checked"
    "admin_verified" -> "Admin verified"
    else -> "Unverified"
} else when(value) {
    "phone_verified" -> "मोबाइल सत्यापित"
    "document_verified" -> "दस्तावेज़ जाँचे"
    "admin_verified" -> "एडमिन सत्यापित"
    else -> "असत्यापित"
}

private fun readCurrentLocation(
    context: Context,
    onLocation: (Location) -> Unit,
    onFailure: (String) -> Unit
) {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = runCatching { manager.getProviders(true) }.getOrDefault(emptyList())
    val cached = providers.mapNotNull { provider ->
        runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
    }.maxByOrNull { it.time }
    if (cached != null && System.currentTimeMillis() - cached.time < 15 * 60 * 1000) {
        onLocation(cached)
        return
    }
    var completed = false
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!completed) {
                completed = true
                runCatching { manager.removeUpdates(this) }
                onLocation(location)
            }
        }
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }
    val started = providers.any { provider ->
        runCatching {
            manager.requestLocationUpdates(provider, 1000L, 0f, listener, Looper.getMainLooper())
            true
        }.getOrDefault(false)
    }
    if (!started) {
        onFailure("No location fix is available. Turn on device location and try again.")
    } else {
        android.os.Handler(Looper.getMainLooper()).postDelayed({
            if (!completed) {
                completed = true
                runCatching { manager.removeUpdates(listener) }
                onFailure("Location is taking too long. Please try again.")
            }
        }, 15000L)
    }
}

private fun resaleCategoryLabel(value: String, hindi: Boolean): String = if (!hindi) value else when (value) {
    "Furniture" -> "फर्नीचर"
    "Kids items" -> "बच्चों का सामान"
    "Electronics" -> "इलेक्ट्रॉनिक्स"
    "Mobile & Accessories" -> "मोबाइल और एक्सेसरीज़"
    "Home Appliances" -> "घरेलू उपकरण"
    "Books & Stationery" -> "किताबें और स्टेशनरी"
    "Home & Kitchen" -> "घर और रसोई"
    "Clothing" -> "कपड़े"
    "Groceries" -> "किराना"
    "Sports & Hobby" -> "खेल और शौक"
    "Tools & Equipment" -> "औज़ार और उपकरण"
    "Vehicles & Parts" -> "वाहन और पुर्ज़े"
    "Other" -> "अन्य"
    else -> value
}

private fun conditionLabel(value: String, hindi: Boolean): String = if (!hindi) when (value) {
    "new" -> "Brand new"
    "like_new" -> "Like new"
    "good" -> "Good"
    "fair" -> "Fair"
    else -> value.replace('_', ' ')
} else when (value) {
    "new" -> "बिल्कुल नया"
    "like_new" -> "लगभग नया"
    "good" -> "अच्छा"
    "fair" -> "ठीक-ठाक"
    else -> value
}
@Composable
private fun ProviderRegistrationDialog(
    hindi: Boolean, verifiedPhone: String, onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, String, String, String, String) -> Unit
) {
    val services = listOf(
        "Electrician", "Plumber", "Mason", "Carpenter", "Painter",
        "House cleaner / Helper", "AC repair", "Appliance repair", "Driver",
        "Mechanic", "Mobile repair", "Computer repair", "Cleaning service",
        "Pest control", "Gardener", "Tutor", "Cook", "Babysitter", "Elder care",
        "Delivery service", "Tailor", "Beauty & Salon", "Photographer",
        "Event services", "Local shop", "Grocery shop", "Pharmacy", "Hardware store",
        "Mobile shop", "Restaurant", "Tool rental", "Equipment rental", "Vehicle rental", "Other"
    )
    var business by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(services.first()) }
    var contactName by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var availability by remember { mutableStateOf("unknown") }
    var openingHours by remember { mutableStateOf("") }
    var rentalTerms by remember { mutableStateOf("") }
    var availabilityExpanded by remember { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (hindi) "सेवा प्रदाता पंजीकरण" else "Register as a service provider") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(business, { business = it.take(80) },
                    label = { Text(if (hindi) "व्यवसाय / दुकान का नाम" else "Business / shop name") }, singleLine = true)
                Box {
                    OutlinedButton(onClick = { categoryExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(categoryLabel(category, hindi))
                    }
                    DropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                        services.forEach { service ->
                            DropdownMenuItem(text = { Text(categoryLabel(service, hindi)) },
                                onClick = { category = service; categoryExpanded = false })
                        }
                    }
                }
                OutlinedTextField(contactName, { contactName = it.take(80) },
                    label = { Text(if (hindi) "संपर्क व्यक्ति" else "Contact person") }, singleLine = true)
                OutlinedTextField(verifiedPhone, {}, enabled = false,
                    label = { Text(if (hindi) "OTP-सत्यापित मोबाइल" else "OTP-verified phone") }, singleLine = true)
                OutlinedTextField(city, { city = it.take(80) },
                    label = { Text(if (hindi) "शहर" else "City") }, singleLine = true)
                OutlinedTextField(area, { area = it.take(100) },
                    label = { Text(if (hindi) "इलाका / कॉलोनी" else "Area / neighbourhood") }, singleLine = true)
                OutlinedTextField(details, { details = it.take(500) },
                    label = { Text(if (hindi) "व्यवसाय / सेवा का विवरण" else "Business / service description") }, minLines = 2)
                Box {
                    OutlinedButton(onClick = { availabilityExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text((if (hindi) "उपलब्धता: " else "Availability: ") + availabilityLabel(availability, hindi))
                    }
                    DropdownMenu(expanded = availabilityExpanded, onDismissRequest = { availabilityExpanded = false }) {
                        listOf("unknown", "available_now", "available_today", "busy", "closed").forEach { status ->
                            DropdownMenuItem(text = { Text(availabilityLabel(status, hindi)) },
                                onClick = { availability = status; availabilityExpanded = false })
                        }
                    }
                }
                OutlinedTextField(openingHours, { openingHours = it.take(200) },
                    label = { Text(if (hindi) "खुलने का समय (जैसे सोम-शनि, 9am-8pm)" else "Opening hours (e.g. Mon-Sat, 9am-8pm)") },
                    singleLine = true)
                if (category.contains("rental", ignoreCase = true)) {
                    OutlinedTextField(rentalTerms, { rentalTerms = it.take(500) },
                        label = { Text(if (hindi) "किराये की शर्तें, जमा राशि और अवधि" else "Rental terms, deposit and duration") },
                        minLines = 2)
                }
                Text(if (hindi) "आपका आवेदन समीक्षा के बाद ही सार्वजनिक होगा।"

                    else "Your application will become public only after moderation.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = business.trim().length >= 2 && contactName.trim().length >= 2 &&
                city.trim().length >= 2 && area.trim().length >= 2,
                onClick = { onSubmit(business.trim(), category, contactName.trim(), city.trim(), area.trim(),
                    details.trim(), availability, openingHours.trim(), rentalTerms.trim()) }) {
                Text(if (hindi) "समीक्षा के लिए भेजें" else "Submit for review")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (hindi) "रद्द करें" else "Cancel") } }
    )
}

