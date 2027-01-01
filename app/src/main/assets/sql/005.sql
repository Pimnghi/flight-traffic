CREATE TABLE amap_station_addresses (
    latitude REAL NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude REAL NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    address TEXT NOT NULL CHECK (length(trim(address)) > 0),
    PRIMARY KEY (latitude, longitude)
);
