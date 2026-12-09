-- 斗罗大陆：神王之路 v11.0 无尽深渊双榜排行榜表结构 (Supabase PostgreSQL)
create table if not exists public.endless_leaderboard (
    id uuid primary key default gen_random_uuid(),
    player_id text not null,
    player_secret text,
    nickname text not null check (char_length(nickname) between 1 and 16),
    board_type text not null check (board_type in ('ROGUELIKE_CLIMB', 'GOD_KING_APEX')),
    martial_soul_id text not null,
    martial_soul_name text not null,
    max_floor integer not null check (max_floor >= 1 and max_floor <= 9999),
    score integer not null check (score >= 0),
    player_level integer not null check (player_level >= 1 and player_level <= 999),
    ring_summary text not null default '',
    god_position text,
    client_version text not null default '11.0',
    updated_at timestamptz not null default now(),
    unique (player_id, board_type)
);

alter table public.endless_leaderboard
    add column if not exists player_secret text;

create index if not exists idx_endless_lb_board_rank
    on public.endless_leaderboard (board_type, max_floor desc, score desc, updated_at asc);

alter table public.endless_leaderboard enable row level security;

-- Revoke direct write and secret column visibility from anon/authenticated; writes go through submit_endless_score RPC
revoke all on public.endless_leaderboard from anon, authenticated;
grant select (
    id,
    player_id,
    nickname,
    board_type,
    martial_soul_id,
    martial_soul_name,
    max_floor,
    score,
    player_level,
    ring_summary,
    god_position,
    client_version,
    updated_at
) on public.endless_leaderboard to anon, authenticated;

drop policy if exists "endless_lb_public_read" on public.endless_leaderboard;
create policy "endless_lb_public_read"
    on public.endless_leaderboard
    for select
    using (true);

drop policy if exists "endless_lb_public_insert" on public.endless_leaderboard;
drop policy if exists "endless_lb_public_update" on public.endless_leaderboard;

create or replace function public.preserve_best_endless_score()
returns trigger
language plpgsql
as $$
begin
    if NEW.max_floor > OLD.max_floor
       or (NEW.max_floor = OLD.max_floor and NEW.score > OLD.score) then
        NEW.updated_at := now();
    else
        NEW.max_floor := OLD.max_floor;
        NEW.score := OLD.score;
        NEW.player_level := OLD.player_level;
        NEW.martial_soul_id := OLD.martial_soul_id;
        NEW.martial_soul_name := OLD.martial_soul_name;
        NEW.ring_summary := OLD.ring_summary;
        NEW.god_position := OLD.god_position;
        NEW.client_version := OLD.client_version;
        NEW.updated_at := OLD.updated_at;
    end if;
    return NEW;
end;
$$;

drop trigger if exists trg_endless_lb_preserve_best on public.endless_leaderboard;
create trigger trg_endless_lb_preserve_best
    before update on public.endless_leaderboard
    for each row
    execute function public.preserve_best_endless_score();

-- Verified write RPC: binds player_id to per-device player_secret so third parties cannot overwrite another player's record
create or replace function public.submit_endless_score(
    p_player_id text,
    p_player_secret text,
    p_board_type text,
    p_nickname text,
    p_martial_soul_id text,
    p_martial_soul_name text,
    p_max_floor integer,
    p_score integer,
    p_player_level integer,
    p_ring_summary text default '',
    p_god_position text default null,
    p_client_version text default '11.0'
)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    v_existing_secret text;
begin
    if char_length(coalesce(p_player_id, '')) not between 6 and 64 then
        raise exception 'invalid player_id';
    end if;
    if char_length(coalesce(p_player_secret, '')) not between 16 and 64 then
        raise exception 'invalid player_secret';
    end if;
    if char_length(coalesce(p_nickname, '')) not between 1 and 16 then
        raise exception 'invalid nickname';
    end if;
    if p_board_type not in ('ROGUELIKE_CLIMB', 'GOD_KING_APEX') then
        raise exception 'invalid board_type';
    end if;
    if p_max_floor not between 1 and 9999 or p_score < 0 or p_player_level not between 1 and 999 then
        raise exception 'invalid score range';
    end if;

    select player_secret into v_existing_secret
    from public.endless_leaderboard
    where player_id = p_player_id and board_type = p_board_type;

    if found and v_existing_secret is not null and v_existing_secret <> p_player_secret then
        raise exception 'player secret mismatch';
    end if;

    insert into public.endless_leaderboard (
        player_id,
        player_secret,
        nickname,
        board_type,
        martial_soul_id,
        martial_soul_name,
        max_floor,
        score,
        player_level,
        ring_summary,
        god_position,
        client_version,
        updated_at
    ) values (
        p_player_id,
        p_player_secret,
        p_nickname,
        p_board_type,
        p_martial_soul_id,
        p_martial_soul_name,
        p_max_floor,
        p_score,
        p_player_level,
        coalesce(p_ring_summary, ''),
        p_god_position,
        coalesce(p_client_version, '11.0'),
        now()
    )
    on conflict (player_id, board_type) do update set
        player_secret = coalesce(public.endless_leaderboard.player_secret, EXCLUDED.player_secret),
        nickname = EXCLUDED.nickname,
        martial_soul_id = EXCLUDED.martial_soul_id,
        martial_soul_name = EXCLUDED.martial_soul_name,
        max_floor = EXCLUDED.max_floor,
        score = EXCLUDED.score,
        player_level = EXCLUDED.player_level,
        ring_summary = EXCLUDED.ring_summary,
        god_position = EXCLUDED.god_position,
        client_version = EXCLUDED.client_version;
end;
$$;

grant execute on function public.submit_endless_score(
    text, text, text, text, text, text, integer, integer, integer, text, text, text
) to anon, authenticated;
