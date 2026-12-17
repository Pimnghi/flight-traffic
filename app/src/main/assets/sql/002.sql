CREATE TABLE favorite_plans (
    city TEXT NOT NULL,
    source TEXT NOT NULL,
    itinerary TEXT NOT NULL,
    snapshot TEXT NOT NULL,
    saved_at INTEGER NOT NULL,
    PRIMARY KEY (city, source, itinerary)
);
