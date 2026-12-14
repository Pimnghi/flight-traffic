CREATE TABLE bus_routes (
    city TEXT NOT NULL, source TEXT NOT NULL, route_id TEXT NOT NULL, direction TEXT NOT NULL,
    name TEXT NOT NULL, number TEXT, origin TEXT, destination TEXT,
    first_bus TEXT, last_bus TEXT, fare TEXT, updated_at INTEGER NOT NULL,
    PRIMARY KEY (city, source, route_id, direction)
);

CREATE TABLE bus_stops (
    city TEXT NOT NULL, source TEXT NOT NULL, stop_id TEXT NOT NULL,
    name TEXT NOT NULL, latitude REAL, longitude REAL, updated_at INTEGER NOT NULL,
    CHECK ((latitude IS NULL) = (longitude IS NULL)),
    CHECK (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180),
    PRIMARY KEY (city, source, stop_id)
);

CREATE TABLE route_stops (
    city TEXT NOT NULL, source TEXT NOT NULL, route_id TEXT NOT NULL, direction TEXT NOT NULL,
    position INTEGER NOT NULL CHECK (position >= 0), stop_id TEXT NOT NULL,
    PRIMARY KEY (city, source, route_id, direction, position),
    FOREIGN KEY (city, source, route_id, direction)
        REFERENCES bus_routes (city, source, route_id, direction) ON DELETE CASCADE,
    FOREIGN KEY (city, source, stop_id) REFERENCES bus_stops (city, source, stop_id)
);
CREATE INDEX routes_by_stop ON route_stops (city, source, stop_id, route_id, direction);

CREATE TABLE favorite_routes (
    city TEXT NOT NULL, source TEXT NOT NULL, route_id TEXT NOT NULL, direction TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    PRIMARY KEY (city, source, route_id, direction),
    FOREIGN KEY (city, source, route_id, direction)
        REFERENCES bus_routes (city, source, route_id, direction) ON DELETE RESTRICT
);
CREATE INDEX routes_by_time ON favorite_routes (city, source, created_at DESC);

CREATE TABLE favorite_stops (
    city TEXT NOT NULL, source TEXT NOT NULL, stop_id TEXT NOT NULL, created_at INTEGER NOT NULL,
    PRIMARY KEY (city, source, stop_id),
    FOREIGN KEY (city, source, stop_id) REFERENCES bus_stops (city, source, stop_id) ON DELETE RESTRICT
);
CREATE INDEX stops_by_time ON favorite_stops (city, source, created_at DESC);

CREATE TABLE search_history (
    id INTEGER PRIMARY KEY AUTOINCREMENT, city TEXT NOT NULL,
    kind TEXT NOT NULL CHECK (kind IN ('ROUTE', 'STOP')),
    keyword TEXT NOT NULL CHECK (length(trim(keyword)) > 0),
    searched_at INTEGER NOT NULL,
    UNIQUE (city, kind, keyword)
);
CREATE INDEX history_by_time ON search_history (city, searched_at DESC, id DESC);
