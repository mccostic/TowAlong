-- Fails loudly (ON_ERROR_STOP) if a matching or access rule is broken.
insert into auth.users values
  ('00000000-0000-0000-0000-00000000000a'),  -- customer
  ('00000000-0000-0000-0000-00000000000b'),  -- flatbed provider
  ('00000000-0000-0000-0000-00000000000c');  -- wheel-lift provider

create function pg_temp.act_as(who text) returns void language sql as
  $$ select set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-00000000000' || who, false) $$;
create function pg_temp.fails(statement text, code text) returns void language plpgsql as $$
begin
  execute statement;
  raise exception 'expected % from: %', code, statement;
exception when others then
  if sqlstate <> code then raise; end if;
end $$;
create function pg_temp.matches(pick_lat float8, pick_lng float8, drop_lat float8, drop_lng float8, rolls boolean default true)
returns bigint language sql as
  $$ select count(*) from public.match_trips(pick_lat, pick_lng, drop_lat, drop_lng, 'CAR', 1500, rolls) $$;

set role authenticated;

select pg_temp.act_as('a'); select public.save_contact('Cara', '506-000-0001');
select pg_temp.act_as('b'); select public.save_contact('Bo', '506-000-0002');
select public.apply_as_provider('Flatbed Co', 'FLATBED', 3500);
select pg_temp.fails($$ select public.set_availability('Moncton', 46.0878, -64.7782, 50) $$, 'PT403');
select pg_temp.act_as('c'); select public.save_contact('Wes', '506-000-0003');
select public.apply_as_provider('Lift Co', 'WHEEL_LIFT', 3500);

reset role;
update public.providers set status = 'APPROVED';
set role authenticated;

-- Moncton -> Salisbury -> Jemseg -> Oromocto -> Fredericton, listed as about to leave
select pg_temp.act_as('b');
select public.post_trip('Moncton', 'Fredericton',
  '[[46.0878,-64.7782],[46.0360,-65.0470],[45.8270,-66.1180],[45.8487,-66.4790],[45.9636,-66.6431]]',
  180);
-- listing again replaces the first one
select public.post_trip('Moncton', 'Fredericton',
  '[[46.0878,-64.7782],[46.0360,-65.0470],[45.8270,-66.1180],[45.8487,-66.4790],[45.9636,-66.6431]]',
  180);
do $$ begin
  assert (select count(*) from public.my_trips()) = 1, 'one listing per truck';
  assert (select count(*) from public.open_trips()) = 0, 'a truck does not see itself';
end $$;

select pg_temp.act_as('a');
do $$ begin
  assert pg_temp.matches(46.0360, -65.0470, 45.8487, -66.4790) = 1, 'request along the route matches';
  assert pg_temp.matches(46.0878, -64.7782, 45.8487, -66.4790) = 1, 'a truck just listed still picks up where it is';
  assert (select count(*) from public.open_trips()) = 1, 'customers see who is heading out';
  assert pg_temp.matches(45.8487, -66.4790, 46.0360, -65.0470) = 0, 'opposite direction is rejected';
  assert pg_temp.matches(46.0360, -65.0470, 45.2733, -66.0633) = 0, 'Saint John is outside the detour';
  assert pg_temp.matches(46.0360, -65.0470, 45.8487, -66.4790, false) = 1, 'flatbed takes a car that does not roll';
  assert (select count(*) from public.match_trips(46.0360, -65.0470, 45.8487, -66.4790, 'CAR', 1500, true, now() + interval '1 day')) = 0,
    'a booking for tomorrow does not match a truck leaving today';
  assert (select count(*) from public.trips) = 0, 'customers cannot read the trips table directly';
end $$;

-- book the flatbed: only it sees the job, and no phone number is shared yet
select public.request_job('Salisbury', 46.0360, -65.0470, 'Oromocto', 45.8487, -66.4790,
  'Sedan', 'CAR', 1500, true, '', null, (select (m->>'id')::uuid from public.match_trips(46.0360, -65.0470, 45.8487, -66.4790, 'CAR', 1500, true) m));
do $$ begin assert (select m->>'contact_phone' from public.my_jobs() m) is null, 'phone hidden before accept'; end $$;
select pg_temp.fails($$ update public.jobs set status = 'DELIVERED' $$, '42501');

select set_config('test.job', (select m->>'id' from public.my_jobs() m), false);
select pg_temp.act_as('c');
select public.set_availability('Moncton', 46.0878, -64.7782, 50);
do $$ begin
  assert (select count(*) from public.nearby_jobs()) = 0, 'a booked job is not offered to others';
  assert (select count(*) from public.jobs) = 0, 'nor readable by them';
end $$;
select pg_temp.fails(format('select public.accept_job(%L)', current_setting('test.job')), 'PT409');

select pg_temp.act_as('b'); select public.decline_job(current_setting('test.job')::uuid);
select pg_temp.act_as('c');
do $$ begin
  assert (select count(*) from public.nearby_jobs()) = 1, 'declined job opens to nearby trucks';
  assert (select m->>'contact_phone' from public.nearby_jobs() m) is null, 'still no phone';
end $$;
select public.accept_job(current_setting('test.job')::uuid);
do $$ begin assert (select m->>'contact_phone' from public.my_jobs() m) = '506-000-0001', 'winner sees the customer'; end $$;

select pg_temp.act_as('b');
select pg_temp.fails(format('select public.accept_job(%L)', current_setting('test.job')), 'PT409');

select pg_temp.act_as('c');
select pg_temp.fails(format('select public.advance_job(%L, ''DELIVERED'')', current_setting('test.job')), 'PT409');
select public.advance_job(current_setting('test.job')::uuid, 'EN_ROUTE');
select public.advance_job(current_setting('test.job')::uuid, 'LOADED');
select pg_temp.act_as('a');
select pg_temp.fails(format('select public.cancel_job(%L)', current_setting('test.job')), 'PT409');
select pg_temp.act_as('c'); select public.advance_job(current_setting('test.job')::uuid, 'DELIVERED');
select pg_temp.act_as('a'); select public.rate_job(current_setting('test.job')::uuid, 5);
select pg_temp.fails(format('select public.rate_job(%L, 1)', current_setting('test.job')), 'PT409');
select pg_temp.fails('select public.job_json(j) from public.jobs j', '42501');

select 'all database rules passed' as result;
