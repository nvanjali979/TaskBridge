-- Service categories with pricing. Rates are net (excluding BTW); BTW is added on top.
-- Prices are illustrative MVP values and can be changed by admins later.
CREATE TABLE service_categories (
    code                    varchar(40)   PRIMARY KEY,
    name                    varchar(80)   NOT NULL,
    description             varchar(500)  NOT NULL,
    callout_fee             numeric(8, 2) NOT NULL CHECK (callout_fee >= 0),
    hourly_rate             numeric(8, 2) NOT NULL CHECK (hourly_rate > 0),
    default_duration_min    integer       NOT NULL CHECK (default_duration_min > 0),
    urgency_multiplier      numeric(4, 2) NOT NULL CHECK (urgency_multiplier >= 1),
    out_of_hours_multiplier numeric(4, 2) NOT NULL CHECK (out_of_hours_multiplier >= 1),
    weekend_multiplier      numeric(4, 2) NOT NULL CHECK (weekend_multiplier >= 1),
    vat_rate                numeric(4, 3) NOT NULL CHECK (vat_rate >= 0 AND vat_rate < 1),
    required_certification  varchar(40),
    sort_order              integer       NOT NULL,
    active                  boolean       NOT NULL DEFAULT true
);

INSERT INTO service_categories
    (code, name, description, callout_fee, hourly_rate, default_duration_min,
     urgency_multiplier, out_of_hours_multiplier, weekend_multiplier, vat_rate, required_certification, sort_order)
VALUES
    ('PLUMBING', 'Plumbing', 'Leaks, taps, toilets, drains and pipework.',
     45.00, 55.00, 90, 1.50, 1.25, 1.20, 0.210, NULL, 10),
    ('ELECTRICAL', 'Electrical repairs', 'Sockets, lighting, switches and fault finding.',
     45.00, 60.00, 90, 1.50, 1.25, 1.20, 0.210, NULL, 20),
    ('BOILER', 'Boiler maintenance', 'Annual servicing and repairs of central heating boilers by certified engineers.',
     60.00, 70.00, 60, 1.50, 1.25, 1.20, 0.210, 'CO_SAFETY', 30),
    ('CLEANING_HOUSE', 'House cleaning', 'Regular, one-off and end-of-tenancy cleaning.',
     0.00, 32.00, 180, 1.30, 1.20, 1.15, 0.210, NULL, 40),
    ('CLEANING_GARDEN', 'Garden cleaning', 'Weeding, leaf clearing, hedge trimming and tidy-ups.',
     0.00, 35.00, 180, 1.30, 1.20, 1.15, 0.210, NULL, 50),
    ('PAINTING', 'Painting', 'Interior and exterior walls, ceilings and woodwork.',
     0.00, 40.00, 240, 1.30, 1.20, 1.15, 0.210, NULL, 60),
    ('APPLIANCE', 'Appliance repair', 'Washing machines, dryers, ovens, dishwashers and fridges.',
     40.00, 55.00, 60, 1.50, 1.25, 1.20, 0.210, NULL, 70),
    ('PEST_CONTROL', 'Pest control', 'Mice, rats, wasps, ants and other pests.',
     60.00, 65.00, 60, 1.50, 1.25, 1.20, 0.210, NULL, 80),
    ('FURNITURE_ASSEMBLY', 'Furniture assembly', 'Flat-pack wardrobes, beds, desks and more.',
     0.00, 38.00, 120, 1.30, 1.20, 1.15, 0.210, NULL, 90);
