package com.example.minecraftclone

// Player skin: a simple blocky character with its own colours.
// All skins are generated in code, no image files.
data class Skin(
    val id: String,
    private val nameRu: String,
    val hair: Int,
    val skinColor: Int,
    val eye: Int,
    val shirt: Int,
    val pants: Int,
    val shoes: Int
) {
    val name: String get() = T.t(nameRu)
}

object Skins {
    val all: List<Skin> = listOf(
        Skin("steve", "Стив",
            0xFF3B2A1A.toInt(), 0xFFD7A17A.toInt(), 0xFF2B3A67.toInt(),
            0xFF2E9E9E.toInt(), 0xFF3B4FA8.toInt(), 0xFF4A4A4A.toInt()),
        Skin("alex", "Алекс",
            0xFFD98C3F.toInt(), 0xFFE8B896.toInt(), 0xFF3E7A4A.toInt(),
            0xFF4E9C46.toInt(), 0xFF7A5230.toInt(), 0xFF5A4636.toInt()),
        Skin("zombie", "Зомби",
            0xFF2F4A2F.toInt(), 0xFF5E9E4A.toInt(), 0xFF1A1A1A.toInt(),
            0xFF2C7A7A.toInt(), 0xFF4A3A7A.toInt(), 0xFF333333.toInt()),
        Skin("creeper", "Крипер",
            0xFF2E7A2E.toInt(), 0xFF4CAF50.toInt(), 0xFF111111.toInt(),
            0xFF3E8E3E.toInt(), 0xFF2E7A2E.toInt(), 0xFF1F5F1F.toInt()),
        Skin("skeleton", "Скелет",
            0xFFBDBDBD.toInt(), 0xFFD9D9D9.toInt(), 0xFF111111.toInt(),
            0xFFB0B0B0.toInt(), 0xFF9E9E9E.toInt(), 0xFF7A7A7A.toInt()),
        Skin("ninja", "Ниндзя",
            0xFF111111.toInt(), 0xFF2B2B2B.toInt(), 0xFFFFFFFF.toInt(),
            0xFF222222.toInt(), 0xFF1A1A1A.toInt(), 0xFFC62828.toInt()),
        Skin("robot", "Робот",
            0xFF78909C.toInt(), 0xFFB0BEC5.toInt(), 0xFF00E5FF.toInt(),
            0xFF546E7A.toInt(), 0xFF37474F.toInt(), 0xFF263238.toInt())
    )

    fun byId(id: String): Skin = all.firstOrNull { it.id == id } ?: all[0]
}
