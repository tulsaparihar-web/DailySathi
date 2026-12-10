# आस-पास (Aas Paas)

**A product of Parihar Digital Labs**  
*आपकी रोज़मर्रा की ज़िंदगी का सच्चा साथी।*

Aas Paas is a free, bilingual Android neighbourhood-help app. Its current release-candidate work is focused on native nearby discovery for local services, repairs, shops, rentals and community goods. The repository name remains **DailySathi**.

## Product principles

- Solve everyday problems with a simple, approachable experience.
- Keep essential functionality free.
- Make Hindi and English first-class.
- Work well on affordable Android phones and slower connections.
- Request location and other permissions only when a feature needs them.
- Show approximate distance, not private home coordinates.
- Be clear about provider verification and user-supplied information.

## Current app

- Kotlin, Jetpack Compose and Material 3.
- Five-tab app structure: Home, Calendar, Tasks, Services and Settings.
- Native Explore Nearby search across approved local providers and active goods listings.
- Provider profiles with availability, hours, rental terms, indicative rates, ratings and verification status.
- Explicit Call, WhatsApp and Directions actions.
- Goods listings for sale, swap and free items, including new and pre-owned condition choices.
- Hindi/English marketplace interface and 2/3/5 km location radius.
- Supabase-backed authentication, provider/listing discovery, posting, contact, reviews and reporting.

See [docs/NEIGHBORHOOD_MARKETPLACE.md](docs/NEIGHBORHOOD_MARKETPLACE.md) for the Phase 1 implementation and release gates, and [docs/PRODUCT_ROADMAP.md](docs/PRODUCT_ROADMAP.md) for the broader roadmap.

## Build and validation

Open the repository in Android Studio with JDK 17. GitHub Actions builds a debug APK, runs JVM unit tests and uploads a short-lived test artifact.

A successful CI run does not mean production Supabase has been configured or that phone OTP, moderation, location, contact actions and other marketplace flows have passed physical-device testing. Apply the SQL files and complete the release gates documented above before public launch.

## Privacy and safety

- Exact service/listing coordinates are stored separately with row-level security.
- Public nearby search returns approximate distance only.
- Seller phone numbers are disclosed only after an authenticated, explicit contact action.
- Listings/providers require moderation before public approval.
- Report records are private to trusted administrators.
- Never grant admin privileges from client-controlled profile fields.

## Explicitly deferred

Photo upload, a dedicated admin console, full shop inventory, rental calendars, community request/offer flows, payments and shipping are not part of this Phase 1 release candidate.

## Brand

- Parent brand: Parihar Digital Labs
- Product: Aas Paas / आस-पास
- Repository: DailySathi
- Tagline: आपकी रोज़मर्रा की ज़िंदगी का सच्चा साथी।
- Product accent: `#2876C7`
- Parent navy: `#123B50`
- Parent teal: `#168D87`
