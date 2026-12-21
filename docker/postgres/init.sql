CREATE DATABASE travexa_identity;
CREATE DATABASE travexa_trip;
CREATE DATABASE travexa_expense;
CREATE DATABASE travexa_notification;
CREATE DATABASE travexa_ai;

\connect travexa_ai
CREATE EXTENSION IF NOT EXISTS vector;
