-- Dev only. Run as a superuser (postgres).
CREATE USER paygate WITH PASSWORD 'paygate';
CREATE DATABASE paygate_merchant OWNER paygate;