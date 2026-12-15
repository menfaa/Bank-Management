-- Kartenzahlungen und SEPA-Überweisungen liegen in einer Tabelle (Single Table Inheritance).
-- Die Spalte girokonto_iban ist nur bei Kartenzahlungen gefüllt und darf deshalb NULL sein.
ALTER TABLE zahlung ADD COLUMN IF NOT EXISTS girokonto_iban VARCHAR(255);
ALTER TABLE zahlung ALTER COLUMN girokonto_iban DROP NOT NULL;
