-- TowAlong schema. Tables are read-only to clients; every write goes through a function below,
-- so the rules (who may accept, which status comes next) live in one place.
create schema if not exists extensions;
create extension if not exists postgis with schema extensions;
set search_path = public, extensions;

create table public.profiles (
  id uuid primary key references auth.users (id) on delete cascade,
  name text not null default '',
  phone text not null default ''
);

create table public.providers (
  user_id uuid primary key references public.profiles (id) on delete cascade,
  business_name text not null,
  truck_type text not null check (truck_type in ('FLATBED', 'WHEEL_LIFT')),
  max_weight_kg int not null check (max_weight_kg > 0),
  -- Change this by hand (dashboard or SQL editor) after checking the documents.
  status text not null default 'PENDING' check (status in ('PENDING', 'APPROVED', 'REJECTED')),
  available_name text,
  available_at geography(point, 4326),
  available_radius_km int not null default 50 check (available_radius_km between 1 and 500)
);

create table public.provider_documents (
  user_id uuid not null references public.providers (user_id) on delete cascade,
  kind text not null check (kind in ('DRIVER_LICENCE', 'VEHICLE_REGISTRATION', 'INSURANCE')),
  path text not null,
  uploaded_at timestamptz not null default now(),
  primary key (user_id, kind)
);

create table public.trips (
  id uuid primary key default gen_random_uuid(),
  provider_id uuid not null references public.providers (user_id) on delete cascade,
  origin_name text not null,
  destination_name text not null,
  route geography(linestring, 4326) not null,
  departure timestamptz not null,
  max_detour_km int not null check (max_detour_km between 1 and 100),
  price_cad int check (price_cad >= 0),
  withdrawn boolean not null default false
);
create index trips_route_idx on public.trips using gist (route);

create table public.jobs (
  id uuid primary key default gen_random_uuid(),
  customer_id uuid not null references public.profiles (id) on delete cascade,
  provider_id uuid references public.providers (user_id),
  offered_to uuid references public.providers (user_id),
  trip_id uuid references public.trips (id) on delete set null,
  pickup_name text not null,
  pickup geography(point, 4326) not null,
  dropoff_name text not null,
  dropoff geography(point, 4326) not null,
  vehicle_description text not null,
  vehicle_class text not null check (vehicle_class in ('MOTORCYCLE', 'CAR', 'SUV', 'PICKUP', 'VAN')),
  weight_kg int not null check (weight_kg > 0),
  rolls boolean not null,
  note text not null default '',
  scheduled_for timestamptz,
  status text not null default 'OPEN'
    check (status in ('OPEN', 'ACCEPTED', 'EN_ROUTE', 'LOADED', 'DELIVERED', 'CANCELLED')),
  rating int check (rating between 1 and 5),
  created_at timestamptz not null default now()
);
create index jobs_open_pickup_idx on public.jobs using gist (pickup) where status = 'OPEN';
create index jobs_customer_idx on public.jobs (customer_id);
create index jobs_provider_idx on public.jobs (provider_id);

---------------------------------------------------------------- helpers

create function public.require_user() returns uuid language plpgsql stable as $$
begin
  if auth.uid() is null then raise sqlstate 'PT401' using message = 'Sign in first'; end if;
  return auth.uid();
end $$;

create function public.is_approved(p_user uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select exists (select 1 from providers where user_id = p_user and status = 'APPROVED')
$$;

create function public.require_approved() returns uuid
language plpgsql stable security definer set search_path = public as $$
declare me uuid := require_user();
begin
  if not is_approved(me) then raise sqlstate 'PT403' using message = 'Your provider account is not approved'; end if;
  return me;
end $$;

-- Mirrors Truck.canCarry in core/model.
create function public.can_carry(truck_type text, max_kg int, vehicle_class text, kg int, rolls boolean)
returns boolean language sql immutable as $$
  select kg <= max_kg and ((rolls and vehicle_class <> 'MOTORCYCLE') or truck_type = 'FLATBED')
$$;

create function public.point(lat double precision, lng double precision) returns extensions.geography
language sql immutable set search_path = public, extensions as $$
  select st_setsrid(st_makepoint(lng, lat), 4326)::geography
$$;

---------------------------------------------------------------- row level security (reads only)

alter table public.profiles enable row level security;
alter table public.providers enable row level security;
alter table public.provider_documents enable row level security;
alter table public.trips enable row level security;
alter table public.jobs enable row level security;

create policy own_profile on public.profiles for select to authenticated using (id = auth.uid());
create policy own_provider on public.providers for select to authenticated using (user_id = auth.uid());
create policy own_documents on public.provider_documents for select to authenticated using (user_id = auth.uid());
create policy own_trips on public.trips for select to authenticated using (provider_id = auth.uid());
-- Jobs hold no phone numbers, so approved providers may see open ones (needed for live updates).
create policy visible_jobs on public.jobs for select to authenticated using (
  auth.uid() in (customer_id, provider_id, offered_to)
  or (status = 'OPEN' and offered_to is null and public.is_approved(auth.uid()))
);

revoke insert, update, delete on public.profiles, public.providers, public.provider_documents,
  public.trips, public.jobs from anon, authenticated;

---------------------------------------------------------------- profile

create function public.my_profile() returns jsonb
language plpgsql stable security definer set search_path = public as $$
declare me uuid := require_user();
begin
  return jsonb_build_object(
    'user_id', me,
    'name', coalesce((select name from profiles where id = me), ''),
    'phone', coalesce((select phone from profiles where id = me), ''),
    'provider', (
      select jsonb_build_object(
        'business_name', p.business_name, 'truck_type', p.truck_type, 'max_weight_kg', p.max_weight_kg,
        'status', p.status, 'available_name', p.available_name,
        'available_lat', extensions.st_y(p.available_at::extensions.geometry),
        'available_lng', extensions.st_x(p.available_at::extensions.geometry),
        'available_radius_km', p.available_radius_km,
        'documents', (select coalesce(jsonb_agg(kind), '[]') from provider_documents d where d.user_id = me))
      from providers p where p.user_id = me));
end $$;

create function public.save_contact(p_name text, p_phone text) returns void
language plpgsql security definer set search_path = public as $$
declare me uuid := require_user();
begin
  insert into profiles (id, name, phone) values (me, trim(p_name), trim(p_phone))
  on conflict (id) do update set name = excluded.name, phone = excluded.phone;
end $$;

-- A new or changed application always goes back to PENDING.
create function public.apply_as_provider(p_business_name text, p_truck_type text, p_max_weight_kg int)
returns void language plpgsql security definer set search_path = public as $$
declare me uuid := require_user();
begin
  if trim(p_business_name) = '' then raise sqlstate 'PT400' using message = 'Enter a business name'; end if;
  insert into profiles (id) values (me) on conflict (id) do nothing;
  insert into providers (user_id, business_name, truck_type, max_weight_kg)
  values (me, trim(p_business_name), p_truck_type, p_max_weight_kg)
  on conflict (user_id) do update
    set business_name = excluded.business_name, truck_type = excluded.truck_type,
        max_weight_kg = excluded.max_weight_kg, status = 'PENDING', available_at = null;
end $$;

create function public.record_document(p_kind text, p_path text) returns void
language plpgsql security definer set search_path = public as $$
declare me uuid := require_user();
begin
  if split_part(p_path, '/', 1) <> me::text then raise sqlstate 'PT403' using message = 'Not your file'; end if;
  insert into provider_documents (user_id, kind, path) values (me, p_kind, p_path)
  on conflict (user_id, kind) do update set path = excluded.path, uploaded_at = now();
end $$;

create function public.set_availability(p_name text, p_lat double precision, p_lng double precision, p_radius_km int)
returns void language plpgsql security definer set search_path = public as $$
declare me uuid := require_approved();
begin
  update providers
  set available_name = p_name,
      available_at = case when p_name is null then null else public.point(p_lat, p_lng) end,
      available_radius_km = p_radius_km
  where user_id = me;
end $$;

---------------------------------------------------------------- trips and matching

create function public.trip_json(t public.trips) returns jsonb
language sql stable security definer set search_path = public, extensions as $$
  select jsonb_build_object(
    'id', t.id, 'provider_id', t.provider_id, 'provider_name', p.business_name,
    'origin_name', t.origin_name, 'destination_name', t.destination_name,
    'route', (select jsonb_agg(jsonb_build_array(st_y(d.geom), st_x(d.geom)) order by d.path)
              from st_dumppoints(t.route::geometry) d),
    'departure', t.departure, 'truck_type', p.truck_type, 'max_weight_kg', p.max_weight_kg,
    'max_detour_km', t.max_detour_km, 'price_cad', t.price_cad)
  from providers p where p.user_id = t.provider_id
$$;

create function public.my_trips() returns setof jsonb
language plpgsql stable security definer set search_path = public as $$
declare me uuid := require_user();
begin
  return query select trip_json(t) from trips t
    where t.provider_id = me and not t.withdrawn order by t.departure;
end $$;

create function public.post_trip(
  p_origin_name text, p_destination_name text, p_route jsonb, p_departure timestamptz,
  p_max_detour_km int, p_price_cad int)
returns void language plpgsql security definer set search_path = public, extensions as $$
declare me uuid := require_approved();
begin
  if p_origin_name = p_destination_name or jsonb_array_length(p_route) < 2 then
    raise sqlstate 'PT400' using message = 'Pick two different towns';
  end if;
  insert into trips (provider_id, origin_name, destination_name, route, departure, max_detour_km, price_cad)
  select me, p_origin_name, p_destination_name,
         st_makeline(st_setsrid(st_makepoint((e.value->>1)::float8, (e.value->>0)::float8), 4326) order by e.ord)::geography,
         p_departure, p_max_detour_km, p_price_cad
  from jsonb_array_elements(p_route) with ordinality as e(value, ord);
end $$;

create function public.withdraw_trip(p_trip_id uuid) returns void
language plpgsql security definer set search_path = public as $$
declare me uuid := require_user();
begin
  update trips set withdrawn = true where id = p_trip_id and provider_id = me;
end $$;

-- Mirrors RouteMatcher in core/model: within the detour limit, pick-up before drop-off along the route,
-- truck not yet past the pick-up, truck able to carry the vehicle; least added driving first.
create function public.match_trips(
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
           greatest(0, extract(epoch from now() - t.departure) / (st_length(t.route) / 1000 / 80 * 3600)) as progress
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

---------------------------------------------------------------- jobs

-- Contact details appear only once a truck has accepted, and only to the two parties.
create function public.job_json(j public.jobs) returns jsonb
language sql stable security definer set search_path = public, extensions as $$
  select jsonb_build_object(
    'id', j.id, 'customer_id', j.customer_id, 'provider_id', j.provider_id, 'offered_to', j.offered_to,
    'trip_id', j.trip_id, 'status', j.status, 'rating', j.rating, 'created_at', j.created_at,
    'pickup_name', j.pickup_name, 'pickup_lat', st_y(j.pickup::geometry), 'pickup_lng', st_x(j.pickup::geometry),
    'dropoff_name', j.dropoff_name, 'dropoff_lat', st_y(j.dropoff::geometry), 'dropoff_lng', st_x(j.dropoff::geometry),
    'vehicle_description', j.vehicle_description, 'vehicle_class', j.vehicle_class,
    'weight_kg', j.weight_kg, 'rolls', j.rolls, 'note', j.note, 'scheduled_for', j.scheduled_for,
    'contact_name', case
      when j.provider_id is null then null
      when auth.uid() = j.customer_id then (select business_name from providers where user_id = j.provider_id)
      when auth.uid() = j.provider_id then (select name from profiles where id = j.customer_id) end,
    'contact_phone', case
      when j.provider_id is null then null
      when auth.uid() = j.customer_id then (select phone from profiles where id = j.provider_id)
      when auth.uid() = j.provider_id then (select phone from profiles where id = j.customer_id) end)
$$;

create function public.my_jobs() returns setof jsonb
language plpgsql stable security definer set search_path = public as $$
declare me uuid := require_user();
begin
  return query select job_json(j) from jobs j
    where me in (j.customer_id, j.provider_id, j.offered_to) order by j.created_at desc;
end $$;

create function public.nearby_jobs() returns setof jsonb
language plpgsql stable security definer set search_path = public, extensions as $$
declare me uuid := require_user();
begin
  return query select job_json(j) from jobs j
    join providers p on p.user_id = me and p.status = 'APPROVED' and p.available_at is not null
    where j.status = 'OPEN' and j.offered_to is null and j.customer_id <> me
      and st_dwithin(j.pickup, p.available_at, p.available_radius_km * 1000)
      and public.can_carry(p.truck_type, p.max_weight_kg, j.vehicle_class, j.weight_kg, j.rolls)
    order by st_distance(j.pickup, p.available_at);
end $$;

create function public.request_job(
  p_pickup_name text, p_pickup_lat float8, p_pickup_lng float8,
  p_dropoff_name text, p_dropoff_lat float8, p_dropoff_lng float8,
  p_vehicle_description text, p_vehicle_class text, p_weight_kg int, p_rolls boolean,
  p_note text, p_scheduled_for timestamptz, p_trip_id uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := require_user();
  booked uuid;
  created jobs;
begin
  if p_pickup_name = p_dropoff_name then raise sqlstate 'PT400' using message = 'Pick-up and drop-off are the same'; end if;
  if not exists (select 1 from profiles where id = me and name <> '' and phone <> '') then
    raise sqlstate 'PT400' using message = 'Add your name and phone number first';
  end if;
  if p_trip_id is not null then
    select provider_id into booked from trips where id = p_trip_id and not withdrawn and provider_id <> me;
    if booked is null then raise sqlstate 'PT409' using message = 'That trip is no longer available'; end if;
  end if;
  insert into jobs (customer_id, offered_to, trip_id, pickup_name, pickup, dropoff_name, dropoff,
                    vehicle_description, vehicle_class, weight_kg, rolls, note, scheduled_for)
  values (me, booked, p_trip_id, p_pickup_name, public.point(p_pickup_lat, p_pickup_lng),
          p_dropoff_name, public.point(p_dropoff_lat, p_dropoff_lng),
          p_vehicle_description, p_vehicle_class, p_weight_kg, p_rolls, p_note, p_scheduled_for)
  returning * into created;
  return job_json(created);
end $$;

-- A single UPDATE with the conditions in its WHERE: when two trucks tap Accept, one row, one winner.
create function public.accept_job(p_job_id uuid) returns void
language plpgsql security definer set search_path = public as $$
declare me uuid := require_approved();
begin
  update jobs set status = 'ACCEPTED', provider_id = me, offered_to = null
  where id = p_job_id and status = 'OPEN' and customer_id <> me and coalesce(offered_to, me) = me
    and exists (select 1 from profiles where id = me and phone <> '')
    and exists (select 1 from providers p where p.user_id = me
                and can_carry(p.truck_type, p.max_weight_kg, jobs.vehicle_class, jobs.weight_kg, jobs.rolls));
  if not found then raise sqlstate 'PT409' using message = 'This job is no longer available'; end if;
end $$;

create function public.decline_job(p_job_id uuid) returns void
language plpgsql security definer set search_path = public as $$
declare me uuid := require_user();
begin
  update jobs set offered_to = null, trip_id = null where id = p_job_id and status = 'OPEN' and offered_to = me;
  if not found then raise sqlstate 'PT409' using message = 'This job has changed'; end if;
end $$;

create function public.advance_job(p_job_id uuid, p_to text) returns void
language plpgsql security definer set search_path = public as $$
declare me uuid := require_approved();
begin
  update jobs set status = p_to
  where id = p_job_id and provider_id = me
    and (status, p_to) in (('ACCEPTED', 'EN_ROUTE'), ('EN_ROUTE', 'LOADED'), ('LOADED', 'DELIVERED'));
  if not found then raise sqlstate 'PT409' using message = 'This job has changed'; end if;
end $$;

create function public.cancel_job(p_job_id uuid) returns void
language plpgsql security definer set search_path = public as $$
declare me uuid := require_user();
begin
  update jobs set status = 'CANCELLED'
  where id = p_job_id and customer_id = me and status in ('OPEN', 'ACCEPTED', 'EN_ROUTE');
  if not found then raise sqlstate 'PT409' using message = 'This job can no longer be cancelled'; end if;
end $$;

create function public.rate_job(p_job_id uuid, p_stars int) returns void
language plpgsql security definer set search_path = public as $$
declare me uuid := require_user();
begin
  update jobs set rating = p_stars
  where id = p_job_id and customer_id = me and status = 'DELIVERED' and rating is null;
  if not found then raise sqlstate 'PT409' using message = 'This job cannot be rated'; end if;
end $$;

---------------------------------------------------------------- function permissions

revoke execute on all functions in schema public from public, anon;
grant execute on all functions in schema public to authenticated;
-- Internal builders take whole rows and must not be callable from outside.
revoke execute on function public.job_json(public.jobs), public.trip_json(public.trips) from authenticated;

---------------------------------------------------------------- live updates and documents

do $$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    alter publication supabase_realtime add table public.jobs, public.trips, public.providers, public.profiles;
  end if;
end $$;

insert into storage.buckets (id, name, public) values ('provider-documents', 'provider-documents', false)
on conflict (id) do nothing;

create policy own_document_files on storage.objects for all to authenticated
  using (bucket_id = 'provider-documents' and (storage.foldername(name))[1] = auth.uid()::text)
  with check (bucket_id = 'provider-documents' and (storage.foldername(name))[1] = auth.uid()::text);
