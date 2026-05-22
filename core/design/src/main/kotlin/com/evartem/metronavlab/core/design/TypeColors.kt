package com.evartem.metronavlab.core.design

import androidx.compose.ui.graphics.Color

object TypeColors {
    private val normal = Color(0xFFA8A878)
    private val fire = Color(0xFFF08030)
    private val water = Color(0xFF6890F0)
    private val electric = Color(0xFFF8D030)
    private val grass = Color(0xFF78C850)
    private val ice = Color(0xFF98D8D8)
    private val fighting = Color(0xFFC03028)
    private val poison = Color(0xFFA040A0)
    private val ground = Color(0xFFE0C068)
    private val flying = Color(0xFFA890F0)
    private val psychic = Color(0xFFF85888)
    private val bug = Color(0xFFA8B820)
    private val rock = Color(0xFFB8A038)
    private val ghost = Color(0xFF705898)
    private val dragon = Color(0xFF7038F8)
    private val dark = Color(0xFF705848)
    private val steel = Color(0xFFB8B8D0)
    private val fairy = Color(0xFFEE99AC)
    private val fallback = Color(0xFF777777)

    fun forType(type: String): Color = when (type.lowercase()) {
        "normal" -> normal
        "fire" -> fire
        "water" -> water
        "electric" -> electric
        "grass" -> grass
        "ice" -> ice
        "fighting" -> fighting
        "poison" -> poison
        "ground" -> ground
        "flying" -> flying
        "psychic" -> psychic
        "bug" -> bug
        "rock" -> rock
        "ghost" -> ghost
        "dragon" -> dragon
        "dark" -> dark
        "steel" -> steel
        "fairy" -> fairy
        else -> fallback
    }
}
