package com.flight.traffic.data.repository

import com.flight.traffic.domain.repository.CityRepository

class DefaultCityRepository : CityRepository {
    override val defaultCity = "珠海市"
}
