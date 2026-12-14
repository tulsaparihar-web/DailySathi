-- Remove the SMS dependency from the neighbourhood Marketplace.
-- Anonymous Supabase users still receive a real auth.uid() and the authenticated role.
-- Seller contact numbers are supplied by the seller and remain hidden from public search.

create or replace function public.create_neighborhood_listing(
    p_title text, p_description text, p_category text, p_listing_type text,
    p_item_condition text, p_price_inr numeric, p_swap_preferences text,
    p_contact_phone text, p_city text, p_area text,
    p_latitude double precision, p_longitude double precision
)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
    new_id uuid;
begin
    if auth.uid() is null then
        raise exception 'A Marketplace session is required';
    end if;

    if p_contact_phone is null or p_contact_phone !~ '^\+?[0-9]{10,15}$' then
        raise exception 'Enter a valid contact number (10 to 15 digits)';
    end if;

    if p_latitude is null or p_longitude is null
       or p_latitude not between -90 and 90
       or p_longitude not between -180 and 180 then
        raise exception 'A valid approximate location is required';
    end if;

    if char_length(trim(coalesce(p_title, ''))) not between 3 and 120 then
        raise exception 'Item title must contain 3 to 120 characters';
    end if;

    if char_length(trim(coalesce(p_city, ''))) not between 2 and 80
       or char_length(trim(coalesce(p_area, ''))) not between 2 and 100 then
        raise exception 'Enter a valid city and neighbourhood';
    end if;

    -- Basic anti-spam guard for anonymous and permanent accounts alike.
    if (
        select count(*)
          from public.neighborhood_listings n
         where n.seller_id = auth.uid()
           and n.created_at > now() - interval '24 hours'
           and n.status <> 'removed'
    ) >= 3 then
        raise exception 'Posting limit reached. You can submit up to 3 items in 24 hours.';
    end if;

    insert into public.neighborhood_listings(
        seller_id, title, description, category, listing_type, item_condition,
        price_inr, swap_preferences, contact_phone, city, area, status
    ) values (
        auth.uid(), trim(p_title), coalesce(p_description, ''), p_category,
        p_listing_type, p_item_condition, coalesce(p_price_inr, 0),
        coalesce(p_swap_preferences, ''), trim(p_contact_phone),
        trim(p_city), trim(p_area), 'pending'
    ) returning id into new_id;

    insert into public.neighborhood_listing_locations(listing_id, latitude, longitude)
    values (new_id, p_latitude, p_longitude);

    return new_id;
end;
$$;

revoke execute on function public.create_neighborhood_listing(text,text,text,text,text,numeric,text,text,text,text,double precision,double precision) from public, anon;
grant execute on function public.create_neighborhood_listing(text,text,text,text,text,numeric,text,text,text,text,double precision,double precision) to authenticated;
