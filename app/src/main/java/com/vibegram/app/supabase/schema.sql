-- ============================================================================
-- VibeGram Supabase Schema (Postgres + Row Level Security + Storage Policies)
-- Mirrors the local Room database (`com.example.data.*`) for hybrid sync.
-- Run this in the Supabase SQL Editor for your project.
-- ============================================================================

create extension if not exists "pgcrypto";

-- ----------------------------------------------------------------------------
-- Helper function for updated_at_ms timestamps (epoch millis for Android sync)
-- ----------------------------------------------------------------------------
create or replace function public.set_updated_at_ms()
returns trigger
language plpgsql
as $$
begin
  new.updated_at_ms = (extract(epoch from now()) * 1000)::bigint;
  return new;
end;
$$;

-- ----------------------------------------------------------------------------
-- 1. PROFILES (extends auth.users)
-- ----------------------------------------------------------------------------
create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  user_handle_id text unique not null,
  email text unique,
  username text unique not null,
  display_name text not null default '',
  bio text not null default '',
  avatar_url text not null default '',
  is_private boolean not null default false,
  is_verified boolean not null default false,
  is_admin boolean not null default false,
  is_suspended boolean not null default false,
  show_online_status boolean not null default true,
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
  updated_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists idx_profiles_username on public.profiles (lower(username));

drop trigger if exists trg_profiles_updated_at on public.profiles;
create trigger trg_profiles_updated_at
  before update on public.profiles
  for each row execute function public.set_updated_at_ms();

-- Automatically create a profile row when a user signs up via Supabase Auth
create or replace function public.handle_new_auth_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  base_username text;
begin
  base_username := coalesce(
    nullif(new.raw_user_meta_data->>'username', ''),
    split_part(coalesce(new.email, new.id::text), '@', 1)
  );
  insert into public.profiles (id, user_handle_id, email, username, display_name)
  values (
    new.id,
    base_username,
    new.email,
    base_username || '_' || substr(replace(new.id::text, '-', ''), 1, 6),
    coalesce(nullif(new.raw_user_meta_data->>'display_name', ''), base_username)
  )
  on conflict (id) do nothing;
  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_auth_user();

-- ----------------------------------------------------------------------------
-- 2. FOLLOWS & BLOCKS
-- ----------------------------------------------------------------------------
create table if not exists public.follows (
  follower_id uuid not null references public.profiles(id) on delete cascade,
  following_id uuid not null references public.profiles(id) on delete cascade,
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (follower_id, following_id),
  check (follower_id <> following_id)
);

create index if not exists idx_follows_following on public.follows (following_id);

create table if not exists public.blocks (
  blocker_id uuid not null references public.profiles(id) on delete cascade,
  blocked_id uuid not null references public.profiles(id) on delete cascade,
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (blocker_id, blocked_id),
  check (blocker_id <> blocked_id)
);

-- ----------------------------------------------------------------------------
-- 3. POSTS & POST MEDIA
-- ----------------------------------------------------------------------------
create table if not exists public.posts (
  id text primary key default gen_random_uuid()::text,
  author_id uuid not null references public.profiles(id) on delete cascade,
  type text not null default 'PHOTO' check (type in ('PHOTO', 'VIDEO', 'REEL')),
  media_url text not null,
  cover_url text not null default '',
  caption text not null default '',
  hashtags_csv text not null default '',
  location text not null default '',
  alt_text text not null default '',
  audience text not null default 'PUBLIC' check (audience in ('PUBLIC', 'FOLLOWERS', 'PRIVATE')),
  music_title text not null default '',
  view_count integer not null default 0,
  is_hidden boolean not null default false,
  is_deleted boolean not null default false,
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
  updated_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists idx_posts_author on public.posts (author_id);
create index if not exists idx_posts_created on public.posts (created_at_ms desc);
create index if not exists idx_posts_type on public.posts (type);

drop trigger if exists trg_posts_updated_at on public.posts;
create trigger trg_posts_updated_at
  before update on public.posts
  for each row execute function public.set_updated_at_ms();

create table if not exists public.post_media (
  id text primary key default gen_random_uuid()::text,
  post_id text not null references public.posts(id) on delete cascade,
  media_url text not null,
  cover_url text not null default '',
  media_type text not null check (media_type in ('PHOTO', 'VIDEO')),
  order_index integer not null default 0,
  width integer not null default 0,
  height integer not null default 0,
  file_size_bytes bigint not null default 0,
  mime_type text not null default '',
  alt_text text not null default '',
  filter_preset text not null default 'Original'
);

create index if not exists idx_post_media_post on public.post_media (post_id, order_index);

-- ----------------------------------------------------------------------------
-- 4. ENGAGEMENT: LIKES, SAVED POSTS, COMMENTS
-- ----------------------------------------------------------------------------
create table if not exists public.post_likes (
  user_id uuid not null references public.profiles(id) on delete cascade,
  post_id text not null references public.posts(id) on delete cascade,
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (user_id, post_id)
);

create index if not exists idx_post_likes_post on public.post_likes (post_id);

create table if not exists public.saved_posts (
  user_id uuid not null references public.profiles(id) on delete cascade,
  post_id text not null references public.posts(id) on delete cascade,
  collection_id text not null default '',
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (user_id, post_id)
);

create table if not exists public.comments (
  id text primary key default gen_random_uuid()::text,
  post_id text not null references public.posts(id) on delete cascade,
  author_id uuid not null references public.profiles(id) on delete cascade,
  parent_comment_id text references public.comments(id) on delete cascade,
  text text not null check (char_length(text) between 1 and 1000),
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
  updated_at_ms bigint not null default 0
);

create index if not exists idx_comments_post on public.comments (post_id, created_at_ms asc);

-- ----------------------------------------------------------------------------
-- 5. REELS & CATEGORIES
-- ----------------------------------------------------------------------------
create table if not exists public.reel_categories (
  id text primary key,
  name text not null,
  slug text unique not null,
  icon text not null default '🎬',
  sort_order integer not null default 0,
  is_active boolean not null default true,
  is_default boolean not null default false,
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create table if not exists public.reels (
  id text primary key default gen_random_uuid()::text,
  creator_id uuid not null references public.profiles(id) on delete cascade,
  post_id text not null references public.posts(id) on delete cascade,
  media_url text not null,
  thumbnail_url text not null default '',
  low_quality_url text not null default '',
  caption text not null default '',
  music_title text not null default '',
  category_id text not null default 'cat_entertainment' references public.reel_categories(id),
  region text not null default 'Global',
  language text not null default 'en',
  duration_ms bigint not null default 15000,
  aspect_ratio real not null default 0.5625,
  hashtags_csv text not null default '',
  is_featured boolean not null default false,
  is_removed boolean not null default false,
  quality_tier text not null default 'AUTO' check (quality_tier in ('AUTO', 'DATA_SAVER', 'HIGH')),
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
  updated_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists idx_reels_created on public.reels (created_at_ms desc, id desc);
create index if not exists idx_reels_category_created on public.reels (category_id, created_at_ms desc, id desc);
create index if not exists idx_reels_creator on public.reels (creator_id);

drop trigger if exists trg_reels_updated_at on public.reels;
create trigger trg_reels_updated_at
  before update on public.reels
  for each row execute function public.set_updated_at_ms();

create table if not exists public.reel_views (
  reel_id text not null references public.reels(id) on delete cascade,
  viewer_id uuid not null references public.profiles(id) on delete cascade,
  watch_duration_ms bigint not null default 0,
  video_duration_ms bigint not null default 15000,
  completion_percent real not null default 0,
  rewatch_count integer not null default 0,
  total_watch_ms bigint not null default 0,
  is_authentic boolean not null default false,
  viewed_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (reel_id, viewer_id)
);

create index if not exists idx_reel_views_viewer on public.reel_views (viewer_id);
create index if not exists idx_reel_views_viewed_at on public.reel_views (viewed_at_ms desc);

create table if not exists public.reel_watch_history (
  id text primary key default gen_random_uuid()::text,
  user_id uuid not null references public.profiles(id) on delete cascade,
  reel_id text not null references public.reels(id) on delete cascade,
  watch_duration_ms bigint not null default 0,
  completion_percent real not null default 0,
  source text not null default 'FOR_YOU',
  feedback text not null default 'NONE' check (feedback in ('NONE', 'SKIP', 'REWATCH', 'NOT_INTERESTED', 'SHARE', 'SAVE')),
  watched_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists idx_watch_history_user_time on public.reel_watch_history (user_id, watched_at_ms desc);
create index if not exists idx_watch_history_reel_feedback on public.reel_watch_history (reel_id, feedback);

create table if not exists public.reel_likes (
  reel_id text not null references public.reels(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (reel_id, user_id)
);

create index if not exists idx_reel_likes_user on public.reel_likes (user_id);

create table if not exists public.user_interests (
  user_id uuid not null references public.profiles(id) on delete cascade,
  category_id text not null references public.reel_categories(id) on delete cascade,
  score double precision not null default 0,
  watch_time_ms bigint not null default 0,
  like_count integer not null default 0,
  share_count integer not null default 0,
  comment_count integer not null default 0,
  save_count integer not null default 0,
  skip_count integer not null default 0,
  not_interested_count integer not null default 0,
  updated_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
  primary key (user_id, category_id)
);

create index if not exists idx_user_interests_score on public.user_interests (user_id, score desc);

create table if not exists public.reel_recommendations (
  id text primary key,
  user_id uuid not null references public.profiles(id) on delete cascade,
  reel_id text not null references public.reels(id) on delete cascade,
  score double precision not null default 0,
  source text not null default 'DISCOVERY',
  reason text not null default '',
  batch_cursor integer not null default 0,
  shown_at_ms bigint not null default 0,
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists idx_reel_recs_user_cursor on public.reel_recommendations (user_id, batch_cursor asc, score desc);

create table if not exists public.trending_reels (
  reel_id text primary key references public.reels(id) on delete cascade,
  trending_score double precision not null default 0,
  recent_watch_time_ms bigint not null default 0,
  avg_completion_percent real not null default 0,
  engagement_score double precision not null default 0,
  share_count integer not null default 0,
  freshness_score double precision not null default 0,
  satisfaction_score double precision not null default 0,
  admin_boost_score double precision not null default 0,
  is_pinned_trending boolean not null default false,
  computed_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists idx_trending_reels_score on public.trending_reels (is_pinned_trending desc, trending_score desc);

create table if not exists public.creator_statistics (
  creator_id uuid primary key references public.profiles(id) on delete cascade,
  total_reels integer not null default 0,
  total_views integer not null default 0,
  total_likes integer not null default 0,
  total_comments integer not null default 0,
  total_shares integer not null default 0,
  total_saves integer not null default 0,
  total_watch_time_ms bigint not null default 0,
  avg_completion_percent real not null default 0,
  engagement_rate real not null default 0,
  is_featured boolean not null default false,
  updated_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists idx_creator_stats_featured on public.creator_statistics (is_featured desc, total_views desc);

create table if not exists public.content_reports (
  id text primary key default gen_random_uuid()::text,
  reel_id text not null references public.reels(id) on delete cascade,
  reporter_id uuid not null references public.profiles(id) on delete cascade,
  reason text not null,
  details text not null default '',
  status text not null default 'OPEN' check (status in ('OPEN', 'REVIEWED', 'DISMISSED', 'REMOVED')),
  reviewed_by_admin_id uuid references public.profiles(id) on delete set null,
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
  resolved_at_ms bigint not null default 0
);

create index if not exists idx_content_reports_reel_status on public.content_reports (reel_id, status);

-- Server-side cursor pagination RPC honoring privacy, blocks, and Not Interested feedback
create or replace function public.get_reels_page(
  p_last_created_at_ms bigint default 9223372036854775807,
  p_last_reel_id text default '',
  p_category_id text default null,
  p_limit integer default 6
)
returns setof public.reels
language sql
stable
security definer
set search_path = public
as $$
  select r.*
  from public.reels r
  left join public.posts p on p.id = r.post_id
  where r.is_removed = false
    and (p_category_id is null or r.category_id = p_category_id)
    and (
      r.created_at_ms < p_last_created_at_ms
      or (r.created_at_ms = p_last_created_at_ms and (p_last_reel_id = '' or r.id < p_last_reel_id))
    )
    and (
      p.id is null
      or public.can_view_post(p.author_id, p.audience, p.is_hidden, p.is_deleted)
    )
    and not exists (
      select 1 from public.reel_watch_history h
      where h.user_id = auth.uid()
        and h.reel_id = r.id
        and h.feedback = 'NOT_INTERESTED'
    )
  order by r.created_at_ms desc, r.id desc
  limit greatest(1, least(p_limit, 50));
$$;

-- ----------------------------------------------------------------------------
-- 6. NOTIFICATIONS & MODERATION REPORTS
-- ----------------------------------------------------------------------------
create table if not exists public.notifications (
  id text primary key default gen_random_uuid()::text,
  recipient_id uuid not null references public.profiles(id) on delete cascade,
  actor_id uuid references public.profiles(id) on delete set null,
  type text not null,
  entity_id text not null default '',
  message text not null default '',
  is_read boolean not null default false,
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists idx_notifications_recipient on public.notifications (recipient_id, created_at_ms desc);

create table if not exists public.reports (
  id text primary key default gen_random_uuid()::text,
  reporter_id uuid not null references public.profiles(id) on delete cascade,
  target_type text not null check (target_type in ('USER', 'POST', 'REEL', 'COMMENT', 'STORY')),
  target_id text not null,
  reason text not null,
  status text not null default 'OPEN' check (status in ('OPEN', 'REVIEWED', 'DISMISSED', 'ACTIONED')),
  created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint
);

-- ============================================================================
-- ROW LEVEL SECURITY (RLS)
-- ============================================================================

alter table public.profiles enable row level security;
alter table public.follows enable row level security;
alter table public.blocks enable row level security;
alter table public.posts enable row level security;
alter table public.post_media enable row level security;
alter table public.post_likes enable row level security;
alter table public.saved_posts enable row level security;
alter table public.comments enable row level security;
alter table public.reel_categories enable row level security;
alter table public.reels enable row level security;
alter table public.reel_views enable row level security;
alter table public.reel_watch_history enable row level security;
alter table public.reel_likes enable row level security;
alter table public.user_interests enable row level security;
alter table public.reel_recommendations enable row level security;
alter table public.trending_reels enable row level security;
alter table public.creator_statistics enable row level security;
alter table public.content_reports enable row level security;
alter table public.notifications enable row level security;
alter table public.reports enable row level security;

-- Helper: can the current user view a post owned by `author_id` with `audience`?
create or replace function public.can_view_post(p_author_id uuid, p_audience text, p_hidden boolean, p_deleted boolean)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select case
    when p_deleted then false
    when p_author_id = auth.uid() then true
    when p_hidden then exists (select 1 from public.profiles where id = auth.uid() and is_admin = true)
    when exists (
      select 1 from public.blocks
      where (blocker_id = p_author_id and blocked_id = auth.uid())
         or (blocker_id = auth.uid() and blocked_id = p_author_id)
    ) then false
    when p_audience = 'PUBLIC' then true
    when p_audience = 'FOLLOWERS' then exists (
      select 1 from public.follows
      where follower_id = auth.uid() and following_id = p_author_id
    )
    else false
  end;
$$;

-- Helper: is current user an admin?
create or replace function public.is_admin_user()
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (select 1 from public.profiles where id = auth.uid() and is_admin = true);
$$;

-- Profiles
create policy "profiles_select_all" on public.profiles
  for select using (true);
create policy "profiles_insert_own" on public.profiles
  for insert with check (auth.uid() = id);
create policy "profiles_update_own" on public.profiles
  for update using (auth.uid() = id) with check (auth.uid() = id);

-- Follows
create policy "follows_select_all" on public.follows
  for select using (true);
create policy "follows_insert_own" on public.follows
  for insert with check (auth.uid() = follower_id);
create policy "follows_delete_own" on public.follows
  for delete using (auth.uid() = follower_id);

-- Blocks (private to blocker)
create policy "blocks_select_own" on public.blocks
  for select using (auth.uid() = blocker_id);
create policy "blocks_insert_own" on public.blocks
  for insert with check (auth.uid() = blocker_id);
create policy "blocks_delete_own" on public.blocks
  for delete using (auth.uid() = blocker_id);

-- Posts
create policy "posts_select_visible" on public.posts
  for select using (public.can_view_post(author_id, audience, is_hidden, is_deleted));
create policy "posts_insert_own" on public.posts
  for insert with check (auth.uid() = author_id);
create policy "posts_update_own" on public.posts
  for update using (auth.uid() = author_id or public.is_admin_user())
  with check (auth.uid() = author_id or public.is_admin_user());
create policy "posts_delete_own" on public.posts
  for delete using (auth.uid() = author_id or public.is_admin_user());

-- Post Media (inherits post visibility/ownership)
create policy "post_media_select_visible" on public.post_media
  for select using (
    exists (
      select 1 from public.posts p
      where p.id = post_id
        and public.can_view_post(p.author_id, p.audience, p.is_hidden, p.is_deleted)
    )
  );
create policy "post_media_write_own" on public.post_media
  for all using (
    exists (select 1 from public.posts p where p.id = post_id and p.author_id = auth.uid())
  ) with check (
    exists (select 1 from public.posts p where p.id = post_id and p.author_id = auth.uid())
  );

-- Post Likes
create policy "post_likes_select_visible" on public.post_likes
  for select using (
    exists (
      select 1 from public.posts p
      where p.id = post_id
        and public.can_view_post(p.author_id, p.audience, p.is_hidden, p.is_deleted)
    )
  );
create policy "post_likes_insert_own" on public.post_likes
  for insert with check (auth.uid() = user_id);
create policy "post_likes_delete_own" on public.post_likes
  for delete using (auth.uid() = user_id);

-- Saved Posts (strictly private to owner)
create policy "saved_posts_manage_own" on public.saved_posts
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- Comments
create policy "comments_select_visible" on public.comments
  for select using (
    exists (
      select 1 from public.posts p
      where p.id = post_id
        and public.can_view_post(p.author_id, p.audience, p.is_hidden, p.is_deleted)
    )
  );
create policy "comments_insert_own" on public.comments
  for insert with check (auth.uid() = author_id);
create policy "comments_update_own" on public.comments
  for update using (auth.uid() = author_id) with check (auth.uid() = author_id);
create policy "comments_delete_own" on public.comments
  for delete using (auth.uid() = author_id or public.is_admin_user());

-- Reel Categories (public read, admin dynamic management)
create policy "reel_categories_select_all" on public.reel_categories
  for select using (true);
create policy "reel_categories_admin_write" on public.reel_categories
  for all using (public.is_admin_user()) with check (public.is_admin_user());

-- Reels
create policy "reels_select_active" on public.reels
  for select using (not is_removed or creator_id = auth.uid() or public.is_admin_user());
create policy "reels_insert_own" on public.reels
  for insert with check (auth.uid() = creator_id);
create policy "reels_update_own_or_admin" on public.reels
  for update using (auth.uid() = creator_id or public.is_admin_user())
  with check (auth.uid() = creator_id or public.is_admin_user());
create policy "reels_delete_own_or_admin" on public.reels
  for delete using (auth.uid() = creator_id or public.is_admin_user());

-- Reel Views
create policy "reel_views_select_own_or_creator" on public.reel_views
  for select using (
    auth.uid() = viewer_id
    or public.is_admin_user()
    or exists (select 1 from public.reels r where r.id = reel_id and r.creator_id = auth.uid())
  );
create policy "reel_views_upsert_own" on public.reel_views
  for all using (auth.uid() = viewer_id) with check (auth.uid() = viewer_id);

-- Reel Watch History (strictly private to user)
create policy "reel_watch_history_manage_own" on public.reel_watch_history
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- Reel Likes
create policy "reel_likes_select_all" on public.reel_likes
  for select using (true);
create policy "reel_likes_insert_own" on public.reel_likes
  for insert with check (auth.uid() = user_id);
create policy "reel_likes_delete_own" on public.reel_likes
  for delete using (auth.uid() = user_id);

-- User Interests (strictly private to user)
create policy "user_interests_manage_own" on public.user_interests
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- Reel Recommendations (strictly private to user)
create policy "reel_recommendations_manage_own" on public.reel_recommendations
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- Trending Reels (public read, admin write/pin)
create policy "trending_reels_select_all" on public.trending_reels
  for select using (true);
create policy "trending_reels_admin_write" on public.trending_reels
  for all using (public.is_admin_user()) with check (public.is_admin_user());

-- Creator Statistics (public read, admin feature/write)
create policy "creator_statistics_select_all" on public.creator_statistics
  for select using (true);
create policy "creator_statistics_admin_write" on public.creator_statistics
  for all using (public.is_admin_user()) with check (public.is_admin_user());

-- Content Reports (reporter submits & views own; admins review & resolve)
create policy "content_reports_insert_own" on public.content_reports
  for insert with check (auth.uid() = reporter_id);
create policy "content_reports_select_own_or_admin" on public.content_reports
  for select using (auth.uid() = reporter_id or public.is_admin_user());
create policy "content_reports_admin_update" on public.content_reports
  for update using (public.is_admin_user()) with check (public.is_admin_user());

-- Notifications (private to recipient)
create policy "notifications_select_own" on public.notifications
  for select using (auth.uid() = recipient_id);
create policy "notifications_update_own" on public.notifications
  for update using (auth.uid() = recipient_id);

-- Reports (reporter sees own; admins see all)
create policy "reports_insert_own" on public.reports
  for insert with check (auth.uid() = reporter_id);
create policy "reports_select_own_or_admin" on public.reports
  for select using (auth.uid() = reporter_id or public.is_admin_user());

-- Seed all 47 default reel categories matching DefaultReelCategories in ReelsEntities.kt
insert into public.reel_categories (id, name, slug, icon, sort_order, is_active, is_default)
values
  ('cat_comedy', 'Comedy', 'comedy', '😂', 0, true, true),
  ('cat_funny_videos', 'Funny Videos', 'funny_videos', '🤣', 1, true, true),
  ('cat_love_stories', 'Love Stories', 'love_stories', '💌', 2, true, true),
  ('cat_romantic_videos', 'Romantic Videos', 'romantic_videos', '❤️', 3, true, true),
  ('cat_sad_shayari', 'Sad Shayari', 'sad_shayari', '💔', 4, true, true),
  ('cat_motivation', 'Motivation', 'motivation', '🔥', 5, true, true),
  ('cat_life_lessons', 'Life Lessons', 'life_lessons', '🌱', 6, true, true),
  ('cat_friendship', 'Friendship', 'friendship', '🤝', 7, true, true),
  ('cat_family', 'Family', 'family', '👨‍👩‍👧', 8, true, true),
  ('cat_entertainment', 'Entertainment', 'entertainment', '🎬', 9, true, true),
  ('cat_dance', 'Dance', 'dance', '💃', 10, true, true),
  ('cat_music', 'Music', 'music', '🎵', 11, true, true),
  ('cat_singing', 'Singing', 'singing', '🎤', 12, true, true),
  ('cat_fashion', 'Fashion', 'fashion', '👗', 13, true, true),
  ('cat_beauty', 'Beauty', 'beauty', '💄', 14, true, true),
  ('cat_lifestyle', 'Lifestyle', 'lifestyle', '✨', 15, true, true),
  ('cat_travel', 'Travel', 'travel', '✈️', 16, true, true),
  ('cat_food', 'Food', 'food', '🍔', 17, true, true),
  ('cat_cooking', 'Cooking', 'cooking', '🍳', 18, true, true),
  ('cat_technology', 'Technology', 'technology', '💻', 19, true, true),
  ('cat_ai_videos', 'AI Videos', 'ai_videos', '🤖', 20, true, true),
  ('cat_gaming', 'Gaming', 'gaming', '🎮', 21, true, true),
  ('cat_sports', 'Sports', 'sports', '⚽', 22, true, true),
  ('cat_education', 'Education', 'education', '📚', 23, true, true),
  ('cat_science', 'Science', 'science', '🔬', 24, true, true),
  ('cat_facts', 'Facts', 'facts', '🧠', 25, true, true),
  ('cat_animals', 'Animals', 'animals', '🐾', 26, true, true),
  ('cat_nature', 'Nature', 'nature', '🌿', 27, true, true),
  ('cat_news', 'News', 'news', '📰', 28, true, true),
  ('cat_devotional', 'Devotional', 'devotional', '🙏', 29, true, true),
  ('cat_art', 'Art', 'art', '🎨', 30, true, true),
  ('cat_photography', 'Photography', 'photography', '📷', 31, true, true),
  ('cat_diy', 'DIY', 'diy', '🛠️', 32, true, true),
  ('cat_fitness', 'Fitness', 'fitness', '💪', 33, true, true),
  ('cat_business', 'Business', 'business', '💼', 34, true, true),
  ('cat_cars', 'Cars', 'cars', '🚗', 35, true, true),
  ('cat_movies', 'Movies', 'movies', '🎥', 36, true, true),
  ('cat_web_series', 'Web Series', 'web_series', '📺', 37, true, true),
  ('cat_anime', 'Anime', 'anime', '⚡', 38, true, true),
  ('cat_memes', 'Memes', 'memes', '😎', 39, true, true),
  ('cat_pranks', 'Pranks', 'pranks', '😜', 40, true, true),
  ('cat_horror', 'Horror', 'horror', '👻', 41, true, true),
  ('cat_mystery', 'Mystery', 'mystery', '🕵️', 42, true, true),
  ('cat_relationship_advice', 'Relationship Advice', 'relationship_advice', '💬', 43, true, true),
  ('cat_indian_culture', 'Indian Culture', 'indian_culture', '🪔', 44, true, true),
  ('cat_international_videos', 'International Videos', 'international_videos', '🌍', 45, true, true),
  ('cat_viral_trends', 'Viral Trends', 'viral_trends', '📈', 46, true, true)
on conflict (id) do nothing;

-- ============================================================================
-- STORAGE BUCKET POLICIES (bucket: vibegram-media)
-- ============================================================================
insert into storage.buckets (id, name, public)
values ('vibegram-media', 'vibegram-media', true)
on conflict (id) do nothing;

create policy "vibegram_media_public_read" on storage.objects
  for select using (bucket_id = 'vibegram-media');

create policy "vibegram_media_auth_upload" on storage.objects
  for insert to authenticated
  with check (
    bucket_id = 'vibegram-media'
    and (storage.foldername(name))[1] = auth.uid()::text
  );

create policy "vibegram_media_owner_delete" on storage.objects
  for delete to authenticated
  using (
    bucket_id = 'vibegram-media'
    and (storage.foldername(name))[1] = auth.uid()::text
  );
