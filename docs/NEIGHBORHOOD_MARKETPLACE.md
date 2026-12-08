# Aas Paas (आस-पास) — Native Neighbourhood Discovery

## Product direction

Aas Paas is a free, bilingual neighbourhood problem-solving app from Parihar Digital Labs. Phase 1 focuses on finding nearby help in one native Android experience: local service providers, repair professionals, shops, rentals and active community goods listings. The repository remains **DailySathi**; the public product name is Aas Paas.

## Phase 1 implementation

The current release-candidate branch includes:

- Native Explore Nearby search across approved service providers and active goods listings; it does not hand discovery searches off to Google Maps.
- Free-text search and shortcuts for local shops, grocery stores, pharmacies, hardware/mobile shops, restaurants, repair providers, tutors, household help and tool/equipment/vehicle rentals.
- Bilingual Hindi/English marketplace UI.
- Provider categories covering repair, household assistance, local shops and rentals.
- Provider profile information for declared availability, opening hours, rental terms, indicative rates, community ratings and evidence-backed verification level.
- Availability filters for available now, available today, busy and closed.
- Explicit Call, WhatsApp and Directions actions. Directions open the user's installed map app after a deliberate tap.
- Goods listings for new, like-new, good and fair-condition items, with sale/swap/free listing types and expanded categories.
- Radius-limited discovery (2 km, 3 km or 5 km). Location is requested only after the user chooses Use location.
- Public listing search returns approximate distance and area, never seller phone numbers or precise coordinates. Seller contact is disclosed only through an authenticated contact action.
- Phone-authenticated posting/contact/review/report flows.
- Provider and goods report submission with duplicate-report prevention.
- PostgreSQL migration CI validates migration application, RLS, key RPCs, provider/listing fields, admin moderation policies and the absence of seller phone numbers in public listing search.

## Trust, privacy and moderation

- Providers and goods listings remain pending until approved by an administrator.
- Provider verification labels are not inferred from the existence of a listing; only evidence-backed verification levels should be shown.
- Private coordinates live in separate RLS-protected tables. Search RPCs return distance only.
- Seller phone numbers are not part of public search results.
- Report records are private to trusted admin accounts. The migration grants report-read and listing-moderation policies only when the authenticated JWT contains `app_metadata.role = admin`.
- Configure admin roles only through trusted Supabase server-side tooling; never allow a client to set its own `app_metadata` role.
- Users should inspect goods in person and avoid advance payments to unknown sellers.

## Backend setup

Apply these files to the target Supabase project in this order:

1. `backend/supabase/schema.sql`
2. `backend/supabase/neighborhood_marketplace.sql`

Then:

- Enable Phone authentication and configure an approved SMS provider and regional delivery settings.
- Add the Supabase project URL and publishable key as GitHub Actions repository secrets named `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY`; do not commit credentials.
- Assign the trusted admin app_metadata role using a secure server-side/admin process.
- Verify RLS policies and RPC permissions in the target project.
- Configure rate limits/CAPTCHA or equivalent abuse controls for public provider application submission before broad promotion.

The CI migration test runs against a temporary PostgreSQL/Supabase-compatible schema. It does **not** apply migrations to the production Supabase project or prove that OTP delivery is configured.

## Remaining release gates

These require access to the owner's production Supabase project or physical Android devices and cannot be truthfully marked complete from repository CI alone:

1. Apply both SQL files to the production Supabase project and verify the resulting policies/functions.
2. Configure SMS OTP and test request, delivery, verification, session persistence and sign-out on real Indian mobile numbers.
3. Configure trusted admin accounts and exercise provider/listing approval, rejection and report review.
4. Test location permission grant/denial, 2/3/5 km radius boundaries and approximate-distance accuracy on physical devices.
5. Test search, availability filters, Call, WhatsApp, Directions, listing contact, posting, reviews and reports end to end against production Supabase.
6. Configure Supabase Storage buckets and restrictive policies before adding public listing/provider photo uploads. Photo upload is intentionally not enabled in this release candidate.
7. Complete accessibility, Hindi/English, low-network and crash checks on representative Android devices.

## CI and release artifact

GitHub Actions builds the debug APK, runs JVM unit tests and uploads the `DailySathi-debug-apk` artifact for 14 days. A green CI run validates the build and unit tests only; it is not a Play Store release or a substitute for production backend and device testing.

## Explicitly deferred

- Provider/listing multi-photo upload and image moderation.
- In-app admin moderation console (moderation is performed through trusted Supabase admin tooling for this phase).
- Full shop inventory/stock management, rental calendars, community requests/offers and neighbourhood social feed.
- Payments, escrow, shipping or commission features.

Keep Phase 1 focused: fast nearby discovery, clear provider information, safe contact and reliable bilingual UX.
