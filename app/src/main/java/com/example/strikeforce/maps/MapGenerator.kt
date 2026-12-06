package com.example.strikeforce.maps

import com.example.strikeforce.model.MapDefinition
import com.example.strikeforce.model.MapId

object MapGenerator {
  fun build(mapId: MapId): MapDefinition = when (mapId) {
    MapId.DUST2 -> Dust2Map.build()
    MapId.AWP_LEGO -> AwpLegoMap.build()
    MapId.OFFICE -> OfficeMap.build()
  }
}
