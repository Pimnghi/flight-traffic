package com.flight.traffic.data.repository

import com.flight.traffic.domain.repository.CityRepository
import com.flight.traffic.domain.model.City

class DefaultCityRepository(city: City = City.ZHUHAI) : CityRepository {
    override val defaultCity = city.label
}
