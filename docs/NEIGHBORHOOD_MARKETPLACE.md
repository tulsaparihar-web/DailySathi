# DailySathi Neighbourhood Marketplace

## Product decision
Aas Paas (आस-पास) is a neighbourhood discovery and assistance platform, not only a second-hand marketplace. It remains free for users. The long-term experience brings nearby needs together:

1. **Buy · Sell · Swap** — brand-new and pre-owned goods, free items and exchanges across household, electronics, mobile, grocery, books, tools, vehicle and other categories.
2. **Services · Repairs** — electricians, plumbers, carpenters, masons, appliance/mobile/AC repair, mechanics, cleaning, installation and maintenance.
3. **Nearby Shops** — grocery, pharmacy, stationery, hardware, clothing, electronics, furniture and other local businesses.
4. **Help · Rentals** — household help, cooks, drivers, tutors, gardeners, equipment/tool rentals and community requests.

The product should offer a unified nearby search over these types, with category, distance, price, condition, availability and rating filters where the data supports them. Community-posted listings and providers are moderated; external map/business discovery may supplement coverage but must be clearly identified as external data.

Current implementation is the foundation, not the complete scope: repair-provider discovery and a community goods feed are connected; brand-new goods and broader product categories are being added now. Explore Nearby currently hands off broad searches to Maps; it is not yet an in-app shop inventory or verified business directory. Nearby shops, rentals and general assistance still require their own structured records, posting flows, moderation rules and in-app search integration before they can be advertised as native Aas Paas listings.

## Radius and privacy
- Default search radius: 3 km. User may choose 2 km, 3 km or 5 km.
- Search is bounded to 2–5 km; no citywide feed.
- Device location is requested only while the feature is in use.
- Exact latitude/longitude is stored in separate private location tables with RLS enabled and no direct client policies.
- Public search RPCs return approximate distance only, never exact coordinates or a street address.
- If location permission is denied, explain why nearby search needs it and let the user retry; do not silently fall back to a broad feed.

## Trust and safety
- A technician is not labelled verified just because a listing exists. Verification levels are unverified, phone_verified, document_verified, and admin_verified; only evidence-backed levels receive a badge.
- Repair rates are indicative ranges with units (per job/hour/item), not guaranteed quotes.
- Community reviews require an authenticated account and one review per user/provider.
- Goods listings (new or pre-owned) require phone-verified sign-in and start in pending moderation state.
- Add report listing, owner mark-as-reserved/sold, listing expiry and admin moderation before public launch.
- Never show a seller's home coordinates. Show neighbourhood/area and approximate distance only.
- Buyers and sellers arrange inspection and local pickup themselves. Warn users not to pay advance deposits to strangers.

## Backend foundation
Apply neighborhood_marketplace.sql after schema.sql in Supabase SQL Editor. It is additive and preserves the existing local-services tables. It creates rate cards, reviews, private location tables, goods listings, reports and radius-limited RPCs. New resale listings are pending until an administrator approves them.

## Android implementation sequence
1. Add the two-section Services experience and location permission/radius selector.
2. Connect nearby repair providers and rate/review detail screens.
3. Expand goods feed for new/pre-owned items, expanded categories, listing detail, create/edit, photo upload, report and mark sold/reserved.
4. Expand shop profiles with opening hours, availability, photos and richer business details.
5. Add rental terms, availability calendars and local-help requests with trust, moderation and safe-contact flows.
6. Add phone OTP gating for write actions and retain read-only browsing.
7. Test location denial, 2/3/5 km boundaries, coordinate privacy, moderation, review uniqueness, and Hindi/English.


## Android implementation status — 8 December 2026

Implemented in the current release-candidate branch:
- Dedicated bilingual Buy · Sell and Repair discovery experience in the Services tab.
- Product listing flow now supports brand-new, like-new, good and fair conditions.
- Product categories expanded to include mobile accessories, home appliances, books and stationery, groceries, tools and equipment, and vehicles and parts.
- Brand-new goods are supported alongside like-new, good and fair pre-owned items.
- Explore Nearby now searches natively in Aas Paas across approved local providers and active goods listings, using free-text intent and shortcuts for shops, pharmacies, hardware, tool/equipment/vehicle rentals, tutors and household help. No Google Maps hand-off is used for this flow.
- Local provider categories include repair and assistance plus local shops, grocery shops, pharmacies, hardware/mobile shops, restaurants and tool/equipment/vehicle rentals.
- Aas Paas Services opens directly into the marketplace; category selector is horizontally scrollable.
- Location permission is requested only after the user taps Use location; search radius is constrained to 2, 3 or 5 km.
- Nearby provider profiles show distance, community rating, verification level, declared availability, opening hours and rental terms where supplied; call and WhatsApp hand-off use explicit user taps.
- Provider registration collects availability, opening hours and rental terms for rental categories; nearby search RPC exposes only these public profile fields and approximate distance.
- Provider detail dialog displays indicative rate cards and community reviews, with authenticated review submission.
- Resale browsing is read-only until phone OTP verification. Posting and seller-contact disclosure require a verified Supabase session.
- Public nearby listing RPC returns neighbourhood, approximate distance and item details, but not the seller phone number. The phone is fetched through an authenticated contact RPC only after the user taps Contact.
- Signed-in users can view their own listings and mark active listings reserved or sold.
- Users can report goods listings and local service/shop/rental providers with a reason and optional details; provider reports are private to moderators and duplicate reports from the same account are blocked.
- PostgreSQL CI applies the additive migration and checks RLS, RPC presence and that the public listing function does not return the seller contact_phone field.

Configuration and release gates still required:
- Add the Supabase project URL and publishable key to the local build configuration / GitHub secrets and enable phone OTP with an approved SMS provider.
- Apply schema.sql first and then neighborhood_marketplace.sql to the target Supabase project.
- Configure and test administrator moderation for pending service-provider and resale listings, including provider reports.
- Add multi-photo upload and listing edit/delete; shop/provider profile basics, availability, opening hours, rental terms, rate-card and review detail are now present in the native profile experience.
- Configure Supabase Storage policies and a moderation-aware photo upload flow before enabling public provider/listing images.
- Verify permission denial, location accuracy, OTP delivery, moderation, report handling and call/WhatsApp flows on physical Android devices.

Do not treat a successful debug build or local PostgreSQL migration test as proof that the production Supabase project is configured or that SMS OTP delivery works.
