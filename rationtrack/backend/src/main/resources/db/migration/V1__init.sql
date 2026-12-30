create table shop (id bigserial primary key, code varchar(20) not null unique, name varchar(100) not null, area varchar(100) not null);
create table app_user (id bigserial primary key, username varchar(50) not null unique, password_hash varchar(100) not null,
  full_name varchar(100) not null, role varchar(20) not null check (role in ('OFFICER','SHOPKEEPER','CARDHOLDER')), shop_id bigint references shop(id));
create table item (id bigserial primary key, name varchar(50) not null unique, unit varchar(10) not null, monthly_quota numeric(10,2) not null check (monthly_quota >= 0));
create table stock (id bigserial primary key, shop_id bigint not null references shop(id), item_id bigint not null references item(id),
  quantity numeric(12,2) not null check (quantity >= 0), unique (shop_id, item_id));
create table ration_txn (id bigserial primary key, cardholder_id bigint not null references app_user(id), shop_id bigint not null references shop(id),
  item_id bigint not null references item(id), quantity numeric(10,2) not null check (quantity > 0), issued_by bigint not null references app_user(id),
  created_at timestamptz not null default now());
create index idx_txn_holder on ration_txn(cardholder_id, item_id, created_at);
create table complaint (id bigserial primary key, cardholder_id bigint not null references app_user(id), shop_id bigint not null references shop(id),
  subject varchar(150) not null, description varchar(1000) not null, status varchar(20) not null default 'OPEN'
  check (status in ('OPEN','IN_PROGRESS','ESCALATED','RESOLVED')), note varchar(500), created_at timestamptz not null default now(), due_at timestamptz not null);
insert into item (name, unit, monthly_quota) values ('Rice','kg',20), ('Sugar','kg',2), ('Wheat','kg',5), ('Toor Dal','kg',1), ('Palm Oil','litre',1);
