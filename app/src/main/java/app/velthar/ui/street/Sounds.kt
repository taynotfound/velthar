package app.velthar.ui.street

import app.velthar.ai.Floor
import app.velthar.ai.Scape
import app.velthar.ui.Room

/** What one hears in a town ([room] = null), a house or a place under the open sky. [people]: how many are about. */
internal fun scapeOf(room: Room?, world: String, climate: Climate, night: Float, people: Int): Scape {
    val white = climate.cover > 0.5f; val crowd = (people / 9f).coerceIn(0f, 1f)
    if (room != null && room.indoors) return Scape(
        inside = true, floor = if (room in STONY) Floor.STONE else Floor.WOOD, rain = climate.rain * 0.8f, wind = if (climate.flakes > 0.2f) 0.3f else 0.08f,
        voices = when (room) { Room.TAVERN -> maxOf(0.6f, crowd); Room.LIBRARY, Room.TEMPLE, Room.OBSERVATORY -> 0f; Room.THEATRE, Room.COUNCIL, Room.SHOP, Room.BAKERY -> 0.22f + crowd * 0.4f; else -> if (people > 2) crowd * 0.5f else 0f },
        fire = when (room) { Room.HALL, Room.TAVERN -> 0.8f; Room.BAKERY, Room.WORKSHOP -> 0.7f; Room.TEMPLE, Room.CHAMBER -> 0.3f; else -> 0f },
        water = if (room == Room.BATH) 0.6f else 0f, hum = if (room == Room.BUNKER || world == "neonia") 0.6f else 0f)
    val wild = room == Room.WOODS || room == Room.GARDEN || room == Room.CAMP || room == Room.RUINS; val wet = climate.rain > 0.1f; val dead = climate.ash || world == "neonia"
    return Scape(
        wind = when { climate.ash -> 0.9f; room == Room.LOOKOUT -> 0.85f; climate.flakes > 0.1f -> 0.6f; else -> 0.28f }, rain = climate.rain,
        voices = when (room) { null -> 0.12f + crowd * 0.3f; Room.MARKET, Room.STAGE, Room.PLAZA -> 0.35f + crowd * 0.5f; else -> crowd * 0.25f } * (1f - 0.75f * night) * if (wet) 0.6f else 1f,
        fire = if (room == Room.CAMP) 0.9f else 0f, water = when (room) { Room.WATERSIDE -> 0.9f; Room.GARDEN -> 0.2f; else -> 0f },
        birds = if (wet || white || dead || night > 0.4f) 0f else if (wild) 0.9f else 0.5f, crickets = if (wet || white || dead || night < 0.6f || climate.autumn > 0.6f) 0f else if (wild) 0.9f else 0.55f,
        hum = if (world == "neonia") 0.8f else 0f, floor = if (white) Floor.SNOW else if (wild) Floor.GRASS else Floor.STONE)
}
private val STONY = setOf(Room.TEMPLE, Room.BATH, Room.BUNKER, Room.OBSERVATORY)
