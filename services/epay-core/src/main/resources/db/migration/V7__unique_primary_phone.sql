CREATE UNIQUE INDEX ux_customer_primary_phone
ON epay_customer.contacts(contact_type, contact_value)
WHERE contact_type = 'PHONE' AND primary_contact = TRUE;
