-- Providers no longer schedule trips: they say where they are heading as they leave.
-- Mirrors RouteMatcher: 20 km detour, and 30 minutes before a truck counts as moving.
set search_path = public, extensions;

-- Listed and not yet due at its destination, at 80 km/h.
create function public.under_way(t public.trips) returns boolean
language sql stable set search_path = public, extensions as $$
  select not t.withdrawn
    and now() < t.departure + interval '30 minutes' + st_length(t.route) / 1000 / 80 * interval '1 hour'
$$;

create or replace function public.my_trips() returns setof jsonb
language plpgsql stable security definer set search_path = public, extensions as $$
declare me uuid := require_user();
begin
  return query select trip_json(t) from trips t where t.provider_id = me and under_way(t);
end $$;

create function public.open_trips() returns setof jsonb
language plpgsql stable security definer set search_path = public, extensions as $$
declare me uuid := require_user();
begin
  return query select trip_json(t) from trips t join providers p on p.user_id = t.provider_id
    where p.status = 'APPROVED' and t.provider_id <> me and under_way(t)
    order by t.departure desc limit 50;
end $$;

drop function public.post_trip(text, text, jsonb, timestamptz, int, int);
create function public.post_trip(p_origin_name text, p_destination_name text, p_route jsonb, p_price_cad int)
returns void language plpgsql security definer set search_path = public, extensions as $$
declare me uuid := require_approved();
begin
  if p_origin_name = p_destination_name or jsonb_array_length(p_route) < 2 then
    raise sqlstate 'PT400' using message = 'Pick two different towns';
  end if;
  update trips set withdrawn = true where provider_id = me and not withdrawn;
  insert into trips (provider_id, origin_name, destination_name, route, departure, max_detour_km, price_cad)
  select me, p_origin_name, p_destination_name,
         st_makeline(st_setsrid(st_makepoint((e.value->>1)::float8, (e.value->>0)::float8), 4326) order by e.ord)::geography,
         now(), 20, p_price_cad
  from jsonb_array_elements(p_route) with ordinality as e(value, ord);
end $$;

create or replace function public.match_trips(
  p_pickup_lat float8, p_pickup_lng float8, p_dropoff_lat float8, p_dropoff_lng float8,
  p_vehicle_class text, p_weight_kg int, p_rolls boolean, p_scheduled_for timestamptz default null)
returns setof jsonb language plpgsql stable security definer set search_path = public, extensions as $$
declare
  me uuid := require_user();
  pick geography := public.point(p_pickup_lat, p_pickup_lng);
  drp geography := public.point(p_dropoff_lat, p_dropoff_lng);
begin
  return query
  with candidates as (
    select t as trip,
           st_distance(t.route, pick) / 1000 as pickup_km,
           st_distance(t.route, drp) / 1000 as dropoff_km,
           st_linelocatepoint(t.route::geometry, pick::geometry) as pickup_at,
           st_linelocatepoint(t.route::geometry, drp::geometry) as dropoff_at,
           greatest(0, extract(epoch from now() - t.departure - interval '30 minutes') / (st_length(t.route) / 1000 / 80 * 3600)) as progress
    from trips t join providers p on p.user_id = t.provider_id
    where not t.withdrawn and p.status = 'APPROVED' and t.provider_id <> me
      and (p_scheduled_for is null or abs(extract(epoch from t.departure - p_scheduled_for)) <= 6 * 3600)
      and public.can_carry(p.truck_type, p.max_weight_kg, p_vehicle_class, p_weight_kg, p_rolls)
      and st_dwithin(t.route, pick, t.max_detour_km * 1000)
      and st_dwithin(t.route, drp, t.max_detour_km * 1000)
  )
  select trip_json(c.trip) || jsonb_build_object(
           'pickup_off_km', c.pickup_km, 'dropoff_off_km', c.dropoff_km,
           'added_minutes', round(2 * (c.pickup_km + c.dropoff_km) / 60 * 60)::int)
  from candidates c
  where c.pickup_at < c.dropoff_at and c.progress < 1 and c.pickup_at >= c.progress
  order by round(2 * (c.pickup_km + c.dropoff_km))::int, (c.trip).departure;
end $$;

revoke execute on function public.open_trips(), public.post_trip(text, text, jsonb, int), public.under_way(public.trips)
  from public, anon;
grant execute on function public.open_trips(), public.post_trip(text, text, jsonb, int) to authenticated;
revoke execute on function public.under_way(public.trips) from authenticated;
