-- 운영(Supabase) public 스키마 (구조만, 데이터 없음)
-- 로컬 Postgres 컨테이너가 처음 만들어질 때(postgres-data/가 비어 있을 때) 자동 실행된다.
--
-- 만든 방법: 운영 DB에 읽기 전용으로 접속해 pg_dump로 덤프 (2026-12-21)
--   pg_dump --schema-only --schema=public --no-owner --no-privileges
--   이후 수정: CREATE SCHEMA public / COMMENT ON SCHEMA 제거(빈 DB에도 이미 있음),
--             \restrict 토큰 줄 제거
--
-- 운영 스키마를 바꿀 때는 docs/migrations에 SQL을 추가하고, 이 파일도 다시 덤프해 갱신한다.
-- 2026-12-23: docs/migrations/2026-12-23_add_foreign_key_indexes.sql의 인덱스 4개를 손으로 추가
--             (pg_dump 출력 형식과 순서에 맞춤. 다음에 다시 덤프하면 같은 내용이 나와야 한다)
-- 2026-12-26: docs/migrations/2026-12-26_add_player_guest.sql의 용병 컬럼·제약을 손으로 반영 (pg_dump 출력과 같음)
-- 2026-12-26: docs/migrations/2026-12-26_add_formation_updated_at.sql의 updated_at 컬럼을 손으로 반영 (pg_dump 출력과 같음)

--
-- PostgreSQL database dump
--

-- Dumped from database version 17.6
-- Dumped by pg_dump version 17.6

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Name: public; Type: SCHEMA; Schema: -; Owner: -
--

--
-- Name: SCHEMA public; Type: COMMENT; Schema: -; Owner: -
--

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: formation; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.formation (
    formation_id bigint NOT NULL,
    user_id uuid NOT NULL,
    team_id bigint NOT NULL,
    name character varying(100) NOT NULL,
    created_at timestamp without time zone DEFAULT now() NOT NULL,
    match_at timestamp with time zone,
    match_place character varying(100),
    opponent character varying(100),
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);

--
-- Name: formation_formation_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.formation_formation_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

--
-- Name: formation_formation_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.formation_formation_id_seq OWNED BY public.formation.formation_id;

--
-- Name: formation_player; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.formation_player (
    fp_id bigint NOT NULL,
    formation_id bigint NOT NULL,
    player_id bigint NOT NULL,
    quarter integer NOT NULL,
    coord_x integer NOT NULL,
    coord_y integer NOT NULL
);

--
-- Name: formation_player_fp_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.formation_player_fp_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

--
-- Name: formation_player_fp_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.formation_player_fp_id_seq OWNED BY public.formation_player.fp_id;

--
-- Name: formation_quarter_referee; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.formation_quarter_referee (
    id bigint NOT NULL,
    formation_id bigint NOT NULL,
    quarter integer NOT NULL,
    referee_name character varying(50),
    created_at timestamp without time zone DEFAULT now() NOT NULL
);

--
-- Name: formation_quarter_referee_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.formation_quarter_referee_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

--
-- Name: formation_quarter_referee_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.formation_quarter_referee_id_seq OWNED BY public.formation_quarter_referee.id;

--
-- Name: player; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.player (
    player_id bigint NOT NULL,
    team_id bigint NOT NULL,
    name character varying(50) NOT NULL,
    back_number integer,
    "position" character varying(20) NOT NULL,
    created_at timestamp without time zone DEFAULT now() NOT NULL,
    is_guest boolean DEFAULT false NOT NULL,
    CONSTRAINT player_back_number_check CHECK (((back_number >= 1) AND (back_number <= 99))),
    CONSTRAINT player_guest_back_number_check CHECK ((is_guest = (back_number IS NULL)))
);

--
-- Name: player_player_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.player_player_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

--
-- Name: player_player_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.player_player_id_seq OWNED BY public.player.player_id;

--
-- Name: team; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.team (
    team_id bigint NOT NULL,
    owner_id uuid NOT NULL,
    name character varying(100) NOT NULL,
    created_at timestamp without time zone DEFAULT now() NOT NULL
);

--
-- Name: team_team_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.team_team_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

--
-- Name: team_team_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.team_team_id_seq OWNED BY public.team.team_id;

--
-- Name: users; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.users (
    user_id uuid NOT NULL,
    email character varying(255),
    password character varying(60),
    username character varying(50) NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    is_verified boolean DEFAULT false NOT NULL,
    email_check_token character varying(36),
    token_expiry_date timestamp without time zone,
    created_at timestamp without time zone DEFAULT now() NOT NULL,
    provider character varying(20) NOT NULL,
    provider_id character varying(255)
);

--
-- Name: user_identity; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_identity (
    identity_id bigint NOT NULL,
    user_id uuid NOT NULL,
    provider character varying(20) NOT NULL,
    provider_id character varying(255) NOT NULL,
    email character varying(255),
    linked_at timestamp with time zone DEFAULT now() NOT NULL
);

--
-- Name: user_identity_identity_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.user_identity_identity_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

--
-- Name: user_identity_identity_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.user_identity_identity_id_seq OWNED BY public.user_identity.identity_id;

--
-- Name: user_identity identity_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_identity ALTER COLUMN identity_id SET DEFAULT nextval('public.user_identity_identity_id_seq'::regclass);

--
-- Name: formation formation_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation ALTER COLUMN formation_id SET DEFAULT nextval('public.formation_formation_id_seq'::regclass);

--
-- Name: formation_player fp_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation_player ALTER COLUMN fp_id SET DEFAULT nextval('public.formation_player_fp_id_seq'::regclass);

--
-- Name: formation_quarter_referee id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation_quarter_referee ALTER COLUMN id SET DEFAULT nextval('public.formation_quarter_referee_id_seq'::regclass);

--
-- Name: player player_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.player ALTER COLUMN player_id SET DEFAULT nextval('public.player_player_id_seq'::regclass);

--
-- Name: team team_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.team ALTER COLUMN team_id SET DEFAULT nextval('public.team_team_id_seq'::regclass);

--
-- Name: formation formation_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation
    ADD CONSTRAINT formation_pkey PRIMARY KEY (formation_id);

--
-- Name: formation_player formation_player_formation_id_player_id_quarter_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation_player
    ADD CONSTRAINT formation_player_formation_id_player_id_quarter_key UNIQUE (formation_id, player_id, quarter);

--
-- Name: formation_player formation_player_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation_player
    ADD CONSTRAINT formation_player_pkey PRIMARY KEY (fp_id);

--
-- Name: formation_quarter_referee formation_quarter_referee_formation_id_quarter_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation_quarter_referee
    ADD CONSTRAINT formation_quarter_referee_formation_id_quarter_key UNIQUE (formation_id, quarter);

--
-- Name: formation_quarter_referee formation_quarter_referee_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation_quarter_referee
    ADD CONSTRAINT formation_quarter_referee_pkey PRIMARY KEY (id);

--
-- Name: player player_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.player
    ADD CONSTRAINT player_pkey PRIMARY KEY (player_id);

--
-- Name: player player_team_id_back_number_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.player
    ADD CONSTRAINT player_team_id_back_number_key UNIQUE (team_id, back_number);

--
-- Name: team team_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.team
    ADD CONSTRAINT team_pkey PRIMARY KEY (team_id);

--
-- Name: users users_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_pkey PRIMARY KEY (user_id);

--
-- Name: user_identity user_identity_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_identity
    ADD CONSTRAINT user_identity_pkey PRIMARY KEY (identity_id);

--
-- Name: user_identity user_identity_provider_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_identity
    ADD CONSTRAINT user_identity_provider_key UNIQUE (provider, provider_id);

--
-- Name: user_identity user_identity_user_provider_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_identity
    ADD CONSTRAINT user_identity_user_provider_key UNIQUE (user_id, provider);

--
-- Name: idx_formation_player_player_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_formation_player_player_id ON public.formation_player USING btree (player_id);

--
-- Name: idx_formation_team_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_formation_team_id ON public.formation USING btree (team_id);

--
-- Name: idx_formation_user_id_team_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_formation_user_id_team_id ON public.formation USING btree (user_id, team_id);

--
-- Name: idx_team_owner_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_team_owner_id ON public.team USING btree (owner_id);

--
-- Name: unique_local_email_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX unique_local_email_idx ON public.users USING btree (email) WHERE ((provider)::text = 'local'::text);

--
-- Name: unique_social_user_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX unique_social_user_idx ON public.users USING btree (provider, provider_id) WHERE (provider_id IS NOT NULL);

--
-- Name: formation_player formation_player_formation_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation_player
    ADD CONSTRAINT formation_player_formation_id_fkey FOREIGN KEY (formation_id) REFERENCES public.formation(formation_id) ON DELETE CASCADE;

--
-- Name: formation_player formation_player_player_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation_player
    ADD CONSTRAINT formation_player_player_id_fkey FOREIGN KEY (player_id) REFERENCES public.player(player_id) ON DELETE CASCADE;

--
-- Name: formation_quarter_referee formation_quarter_referee_formation_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation_quarter_referee
    ADD CONSTRAINT formation_quarter_referee_formation_id_fkey FOREIGN KEY (formation_id) REFERENCES public.formation(formation_id) ON DELETE CASCADE;

--
-- Name: formation formation_team_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation
    ADD CONSTRAINT formation_team_id_fkey FOREIGN KEY (team_id) REFERENCES public.team(team_id) ON DELETE CASCADE;

--
-- Name: formation formation_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.formation
    ADD CONSTRAINT formation_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(user_id) ON DELETE CASCADE;

--
-- Name: player player_team_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.player
    ADD CONSTRAINT player_team_id_fkey FOREIGN KEY (team_id) REFERENCES public.team(team_id) ON DELETE CASCADE;

--
-- Name: team team_owner_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.team
    ADD CONSTRAINT team_owner_id_fkey FOREIGN KEY (owner_id) REFERENCES public.users(user_id) ON DELETE CASCADE;

--
-- Name: user_identity user_identity_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_identity
    ADD CONSTRAINT user_identity_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(user_id) ON DELETE CASCADE;

--
-- Row Level Security: Supabase Data API 경로를 막는다 (정책 없음, 소유자는 검사 제외)
--

ALTER TABLE public.formation ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.formation_player ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.formation_quarter_referee ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.player ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.team ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_identity ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.users ENABLE ROW LEVEL SECURITY;

--
-- PostgreSQL database dump complete
--
