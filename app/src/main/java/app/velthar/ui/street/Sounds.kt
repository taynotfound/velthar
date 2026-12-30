package app.velthar.ui.street

import app.velthar.ai.Floor
import app.velthar.ai.Scape
import app.velthar.ui.Room

/** What one hears in a town ([room] = null), a house or a place under the open sky. [people]: how many are about. */
internal fun scapeOf(room: Room?, world: String, climate: Climate, night: Float, people: Int): Scape {
    val white = climate.cover > 0.5f; val crowd = (people / 9f).coerceIn(0f, 1f)
    if (world == "winzig" && room == Room.PLAZA) return Scape(inside = true, hum = 0.35f, drip = 0.25f, floor = Floor.STONE)   // the fridge, and the tap nobody ever mends
    if (room == Room.CAVE) return Scape(inside = true, drip = 0.9f, water = 0.12f, floor = Floor.STONE)
    if (room == Room.DUNGEON) return Scape(inside = true, drip = 0.4f, fire = 0.4f, floor = Floor.STONE)
    when (room) { Room.STARSHIP, Room.CORRIDOR -> return Scape(inside = true, hum = 0.8f, floor = Floor.STONE); Room.WARD -> return Scape(inside = true, hum = 0.25f, rain = climate.rain * 0.6f, floor = Floor.STONE)
        Room.COMPARTMENT -> return Scape(inside = true, hum = 0.55f, rain = climate.rain * 0.8f, voices = crowd * 0.2f); Room.STORE -> return Scape(inside = true, hum = 0.45f, voices = 0.2f + crowd * 0.3f, floor = Floor.STONE); Room.CLASSROOM -> return Scape(inside = true, rain = climate.rain * 0.8f, voices = 0.12f + crowd * 0.3f); else -> {} }
    if (room != null && room.indoors) return Scape(
        inside = true, floor = if (room in STONY) Floor.STONE else Floor.WOOD, rain = climate.rain * 0.8f, wind = 0f, bustle = when (room) { Room.TAVERN, Room.THEATRE -> 0.8f; Room.SHOP, Room.BAKERY -> 0.3f; else -> 0f },
        voices = when (room) { Room.TAVERN -> maxOf(0.6f, crowd); Room.LIBRARY, Room.TEMPLE, Room.OBSERVATORY -> 0f; Room.THEATRE, Room.COUNCIL, Room.SHOP, Room.BAKERY -> 0.22f + crowd * 0.4f; else -> if (people > 2) crowd * 0.5f else 0f },
        fire = when (room) { Room.HALL, Room.TAVERN -> 0.8f; Room.BAKERY, Room.WORKSHOP -> 0.7f; Room.TEMPLE, Room.CHAMBER -> 0.3f; else -> 0f },
        water = if (room == Room.BATH) 0.6f else 0f, hum = if (room == Room.BUNKER || world == "neonia") 0.6f else 0f)
    val wild = room == Room.WOODS || room == Room.GARDEN || room == Room.CAMP || room == Room.RUINS || room == Room.BRIDGE || room == Room.GRAVEYARD; val wet = climate.rain > 0.1f; val dead = climate.ash || world == "neonia" || room == Room.NEON
    return Scape(
        wind = when { climate.ash -> 0.7f; room == Room.LOOKOUT || room == Room.PASS || room == Room.DESERT -> 0.6f; room == Room.SHIP -> if (app.velthar.ui.landOf(world).aloft) 0.7f else 0.35f; wild || room == Room.WATERSIDE -> 0.15f; else -> 0.05f }, rain = climate.rain,
        voices = when (room) { null -> 0.4f + crowd * 0.3f; Room.MARKET, Room.STAGE, Room.PLAZA -> 0.6f + crowd * 0.4f; Room.HARBOUR, Room.ALLEY, Room.NEON, Room.PLATFORM -> 0.35f; else -> crowd * 0.25f } * (1f - 0.7f * night) * if (wet) 0.6f else 1f, bustle = if (wild || climate.ash || room == Room.WATERSIDE || room == Room.LOOKOUT) 0f else 0.9f - 0.65f * night,
        fire = if (room == Room.CAMP) 0.9f else 0f, water = when (room) { Room.WATERSIDE -> 0.9f; Room.SHIP -> if (app.velthar.ui.landOf(world).aloft) 0f else 0.9f; Room.HARBOUR, Room.BRIDGE -> 0.6f; Room.GARDEN -> 0.2f; else -> 0f },
        birds = if (wet || white || dead || night > 0.4f || room == Room.PASS || room == Room.DESERT) 0f else if (wild) 0.9f else 0.3f, crickets = if (wet || white || dead || night < 0.6f || room == Room.PASS || room == Room.SHIP || climate.autumn > 0.6f) 0f else if (wild) 0.7f else 0.12f,
        hum = if (world == "neonia" || room == Room.NEON) 0.8f else 0f, floor = if (white || room == Room.PASS) Floor.SNOW else if (wild) Floor.GRASS else Floor.STONE)
}
private val STONY = setOf(Room.TEMPLE, Room.BATH, Room.BUNKER, Room.OBSERVATORY)
