-- 斗罗大陆：神王之路 v10.0 无尽深渊双榜排行榜表结构 (Supabase PostgreSQL)
create table if not exists public.endless_leaderboard (
    id uuid primary key default gen_random_uuid(),
    player_id text not null,
    nickname text not null check (char_length(nickname) between 1 and 16),
    board_type text not null check (board_type in ('ROGUELIKE_CLIMB', 'GOD_KING_APEX')),
    martial_soul_id text not null,
    martial_soul_name text not null,
    max_floor integer not null check (max_floor >= 1 and max_floor <= 9999),
    score integer not null check (score >= 0),
    player_level integer not null check (player_level >= 1 and player_level <= 999),
    ring_summary text not null default '',
    god_position text,
    client_version text not null default '10.0',
    updated_at timestamptz not null default now(),
    unique (player_id, board_type)
);

create index if not exists idx_endless_lb_board_rank
    on public.endless_leaderboard (board_type, max_floor desc, score desc, updated_at asc);

alter table public.endless_leaderboard enable row level security;

grant select, insert, update on public.endless_leaderboard to anon, authenticated;

drop policy if exists "endless_lb_public_read" on public.endless_leaderboard;
create policy "endless_lb_public_read"
    on public.endless_leaderboard
    for select
    using (true);

drop policy if exists "endless_lb_public_insert" on public.endless_leaderboard;
create policy "endless_lb_public_insert"
    on public.endless_leaderboard
    for insert
    with check (
        char_length(player_id) between 6 and 64
        and char_length(nickname) between 1 and 16
        and max_floor >= 1
        and score >= 0
    );

drop policy if exists "endless_lb_public_update" on public.endless_leaderboard;
create policy "endless_lb_public_update"
    on public.endless_leaderboard
    for update
    using (true)
    with check (
        char_length(player_id) between 6 and 64
        and char_length(nickname) between 1 and 16
        and max_floor >= 1
        and score >= 0
    );

create or replace function public.preserve_best_endless_score()
returns trigger
language plpgsql
as $$
begin
    if OLD.max_floor > NEW.max_floor
       or (OLD.max_floor = NEW.max_floor and OLD.score > NEW.score) then
        NEW.max_floor := OLD.max_floor;
        NEW.score := OLD.score;
        NEW.player_level := OLD.player_level;
        NEW.martial_soul_id := OLD.martial_soul_id;
        NEW.martial_soul_name := OLD.martial_soul_name;
        NEW.ring_summary := OLD.ring_summary;
        NEW.god_position := OLD.god_position;
        NEW.client_version := OLD.client_version;
    end if;
    NEW.updated_at := now();
    return NEW;
end;
$$;

drop trigger if exists trg_endless_lb_preserve_best on public.endless_leaderboard;
create trigger trg_endless_lb_preserve_best
    before update on public.endless_leaderboard
    for each row
    execute function public.preserve_best_endless_score();
