-- Forward migration: allow the Buy · Sell · Swap nearby feed to search up to 10 km.
-- This is intentionally limited to neighborhood listings; Repair search is unchanged.
-- Apply after neighborhood_marketplace.sql on databases where that migration is already deployed.

drop function if exists public.find_nearby_neighborhood_listings(double precision, double precision, double precision, text);

create function public.find_nearby_neighborhood_listings(
    p_latitude double precision,
    p_longitude double precision,
    p_radius_km double precision default 3,
    p_category text default null
)
returns table (
    id uuid,
    title text,
    description text,
    category text,
    listing_type text,
    item_condition text,
    price_inr numeric,
    swap_preferences text,
    status text,
    city text,
    area text,
    created_at timestamptz,
    distance_km double precision
)
language sql
stable
security definer
set search_path = public
as $$
    select
        n.id,
        n.title,
        n.description,
        n.category,
        n.listing_type,
        n.item_condition,
        n.price_inr,
        n.swap_preferences,
        n.status,
        n.city,
        n.area,
        n.created_at,
        6371 * 2 * asin(sqrt(
            power(sin(radians(l.latitude - p_latitude) / 2), 2) +
            cos(radians(p_latitude)) * cos(radians(l.latitude)) *
            power(sin(radians(l.longitude - p_longitude) / 2), 2)
        )) as distance_km
    from public.neighborhood_listings n
    join public.neighborhood_listing_locations l on l.listing_id = n.id
    where n.status = 'active'
      and n.expires_at > now()
      and p_latitude between -90 and 90
      and p_longitude between -180 and 180
      and p_radius_km between 2 and 10
      and (p_category is null or n.category = p_category)
      and 6371 * 2 * asin(sqrt(
            power(sin(radians(l.latitude - p_latitude) / 2), 2) +
            cos(radians(p_latitude)) * cos(radians(l.latitude)) *
            power(sin(radians(l.longitude - p_longitude) / 2), 2)
      )) <= p_radius_km
    order by n.created_at desc
    limit 100;
$$;

revoke execute on function public.find_nearby_neighborhood_listings(double precision, double precision, double precision, text) from public;
grant execute on function public.find_nearby_neighborhood_listings(double precision, double precision, double precision, text) to anon, authenticated;
