-- Dev only. Run as a superuser (postgres).
CREATE USER paygate WITH PASSWORD 'paygate';
CREATE DATABASE paygate_merchant OWNER paygate;
CREATE DATABASE paygate_payment OWNER paygate;
CREATE DATABASE paygate_vault OWNER paygate;
CREATE DATABASE paygate_ledger OWNER paygate;