-- SalonDesk core schema.
-- Conventions: uuid ids, timestamptz times (UTC), money in paise (bigint), enums as text + CHECK.
-- Every salon-owned table has salon_id.

-- Needed for the no-double-booking rule (lets a GiST index compare uuid with "=").
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- Login accounts: platform admin, salon owners and staff.
CREATE TABLE app_user (
    id                   uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    email                text        NOT NULL,
    password_hash        text        NOT NULL,
    full_name            text        NOT NULL,
    must_change_password boolean     NOT NULL DEFAULT true,
    platform_admin       boolean     NOT NULL DEFAULT false,
    enabled              boolean     NOT NULL DEFAULT true,
    created_at           timestamptz NOT NULL DEFAULT now(),
    updated_at           timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT app_user_email_unique    UNIQUE (email),
    CONSTRAINT app_user_email_lowercase CHECK (email = lower(email))
);

-- A salon (one customer of SalonDesk).
CREATE TABLE salon (
    id                  uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    slug                text        NOT NULL,
    name                text        NOT NULL,
    phone               text        NOT NULL,
    address             text,
    timezone            text        NOT NULL DEFAULT 'Asia/Kolkata',
    slot_step_min       integer     NOT NULL DEFAULT 15,
    booking_window_days integer     NOT NULL DEFAULT 30,
    min_notice_min      integer     NOT NULL DEFAULT 60,
    auto_confirm        boolean     NOT NULL DEFAULT true,
    pending_expiry_min  integer     NOT NULL DEFAULT 120,
    status              text        NOT NULL DEFAULT 'ACTIVE',
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT salon_slug_unique   UNIQUE (slug),
    CONSTRAINT salon_slug_format   CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$' AND length(slug) BETWEEN 3 AND 40),
    CONSTRAINT salon_phone_format  CHECK (phone ~ '^[6-9][0-9]{9}$'),
    CONSTRAINT salon_slot_step     CHECK (slot_step_min IN (5, 10, 15, 20, 30)),
    CONSTRAINT salon_window        CHECK (booking_window_days BETWEEN 1 AND 90),
    CONSTRAINT salon_min_notice    CHECK (min_notice_min BETWEEN 0 AND 1440),
    CONSTRAINT salon_pending_expiry CHECK (pending_expiry_min BETWEEN 15 AND 1440),
    CONSTRAINT salon_status        CHECK (status IN ('ACTIVE', 'SUSPENDED'))
);

-- A stylist.
CREATE TABLE staff (
    id            uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    salon_id      uuid        NOT NULL REFERENCES salon (id),
    name          text        NOT NULL,
    phone         text,
    active        boolean     NOT NULL DEFAULT true,
    display_order integer     NOT NULL DEFAULT 0,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT staff_phone_format CHECK (phone IS NULL OR phone ~ '^[6-9][0-9]{9}$'),
    -- Lets booking check that its stylist belongs to the same salon.
    CONSTRAINT staff_id_salon_unique UNIQUE (id, salon_id)
);
CREATE INDEX staff_salon_idx ON staff (salon_id);

-- Which user belongs to which salon, and as what. One salon per account in v1.
CREATE TABLE salon_member (
    id         uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    salon_id   uuid        NOT NULL REFERENCES salon (id),
    user_id    uuid        NOT NULL REFERENCES app_user (id),
    role       text        NOT NULL,
    staff_id   uuid        REFERENCES staff (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT salon_member_user_unique UNIQUE (user_id),
    CONSTRAINT salon_member_role        CHECK (role IN ('OWNER', 'STAFF')),
    -- Staff logins are linked to a stylist; owner logins are not.
    CONSTRAINT salon_member_staff_link  CHECK ((role = 'STAFF') = (staff_id IS NOT NULL))
);
CREATE INDEX salon_member_salon_idx ON salon_member (salon_id);

-- A service on the salon's menu.
CREATE TABLE service (
    id           uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    salon_id     uuid        NOT NULL REFERENCES salon (id),
    name         text        NOT NULL,
    category     text,
    price_paise  bigint      NOT NULL,
    duration_min integer     NOT NULL,
    active       boolean     NOT NULL DEFAULT true,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT service_price    CHECK (price_paise >= 0),
    CONSTRAINT service_duration CHECK (duration_min BETWEEN 5 AND 480 AND duration_min % 5 = 0)
);
CREATE INDEX service_salon_idx ON service (salon_id);

-- Which stylist does which service.
CREATE TABLE staff_service (
    staff_id   uuid NOT NULL REFERENCES staff (id) ON DELETE CASCADE,
    service_id uuid NOT NULL REFERENCES service (id) ON DELETE CASCADE,
    PRIMARY KEY (staff_id, service_id)
);

-- Weekly working blocks per stylist. Several blocks per day are allowed; the gaps are breaks.
CREATE TABLE working_hours (
    id          uuid    PRIMARY KEY DEFAULT gen_random_uuid(),
    staff_id    uuid    NOT NULL REFERENCES staff (id) ON DELETE CASCADE,
    day_of_week integer NOT NULL,
    start_time  time    NOT NULL,
    end_time    time    NOT NULL,
    CONSTRAINT working_hours_day   CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT working_hours_order CHECK (start_time < end_time)
);
CREATE INDEX working_hours_staff_idx ON working_hours (staff_id);

-- Leave or blocked time for a stylist.
CREATE TABLE staff_time_off (
    id         uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    staff_id   uuid        NOT NULL REFERENCES staff (id) ON DELETE CASCADE,
    starts_at  timestamptz NOT NULL,
    ends_at    timestamptz NOT NULL,
    reason     text,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT staff_time_off_order CHECK (starts_at < ends_at)
);
CREATE INDEX staff_time_off_staff_idx ON staff_time_off (staff_id, starts_at);

-- A salon's customer. Customers have no login.
CREATE TABLE customer (
    id         uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    salon_id   uuid        NOT NULL REFERENCES salon (id),
    phone      text        NOT NULL,
    name       text        NOT NULL,
    blocked    boolean     NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT customer_phone_format CHECK (phone ~ '^[6-9][0-9]{9}$'),
    CONSTRAINT customer_phone_unique UNIQUE (salon_id, phone),
    -- Lets booking check that its customer belongs to the same salon.
    CONSTRAINT customer_id_salon_unique UNIQUE (id, salon_id)
);

-- An appointment with one stylist.
CREATE TABLE booking (
    id                uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    salon_id          uuid        NOT NULL REFERENCES salon (id),
    staff_id          uuid        NOT NULL,
    customer_id       uuid        NOT NULL,
    starts_at         timestamptz NOT NULL,
    ends_at           timestamptz NOT NULL,
    status            text        NOT NULL,
    source            text        NOT NULL,
    total_paise       bigint      NOT NULL,
    expires_at        timestamptz,
    manage_token_hash text,
    notes             text,
    version           bigint      NOT NULL DEFAULT 0,
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT booking_staff_same_salon
        FOREIGN KEY (staff_id, salon_id) REFERENCES staff (id, salon_id),
    CONSTRAINT booking_customer_same_salon
        FOREIGN KEY (customer_id, salon_id) REFERENCES customer (id, salon_id),
    CONSTRAINT booking_status CHECK (status IN ('PENDING', 'CONFIRMED', 'COMPLETED', 'NO_SHOW', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT booking_source CHECK (source IN ('ONLINE', 'WALK_IN', 'PHONE')),
    CONSTRAINT booking_total  CHECK (total_paise >= 0),
    CONSTRAINT booking_time_order CHECK (starts_at < ends_at),
    CONSTRAINT booking_manage_token_unique UNIQUE (manage_token_hash),
    -- The no-double-booking rule: one stylist cannot have two active bookings whose times overlap.
    -- '[)' means 10:00-11:00 and 11:00-12:00 do not overlap.
    CONSTRAINT booking_no_overlap EXCLUDE USING gist (
        staff_id WITH =,
        tstzrange(starts_at, ends_at, '[)') WITH &&
    ) WHERE (status IN ('PENDING', 'CONFIRMED'))
);
CREATE INDEX booking_salon_time_idx ON booking (salon_id, starts_at);
CREATE INDEX booking_staff_time_idx ON booking (staff_id, starts_at);
CREATE INDEX booking_pending_expiry_idx ON booking (expires_at) WHERE status = 'PENDING';

-- Services inside a booking. Name, price and duration are copied at booking time,
-- so later menu changes do not change past bookings.
CREATE TABLE booking_item (
    id           uuid    PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id   uuid    NOT NULL REFERENCES booking (id) ON DELETE CASCADE,
    service_id   uuid    NOT NULL REFERENCES service (id),
    service_name text    NOT NULL,
    price_paise  bigint  NOT NULL,
    duration_min integer NOT NULL,
    position     integer NOT NULL,
    CONSTRAINT booking_item_price    CHECK (price_paise >= 0),
    CONSTRAINT booking_item_duration CHECK (duration_min > 0),
    CONSTRAINT booking_item_position UNIQUE (booking_id, position)
);
