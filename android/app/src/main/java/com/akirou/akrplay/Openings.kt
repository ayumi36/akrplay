package com.akirou.akrplay

// Common openings by their first moves (SAN). The longest line the game started with wins.
private val OPENINGS: List<Pair<List<String>, String>> = listOf(
    "e4" to "King's Pawn Opening",
    "e4 e5" to "King's Pawn Game",
    "e4 e5 Nf3 Nc6 Bb5" to "Ruy Lopez",
    "e4 e5 Nf3 Nc6 Bb5 a6" to "Ruy Lopez: Morphy Defence",
    "e4 e5 Nf3 Nc6 Bb5 Nf6" to "Ruy Lopez: Berlin Defence",
    "e4 e5 Nf3 Nc6 Bb5 a6 Ba4 Nf6 O-O Be7" to "Ruy Lopez: Closed",
    "e4 e5 Nf3 Nc6 Bc4" to "Italian Game",
    "e4 e5 Nf3 Nc6 Bc4 Bc5" to "Italian Game: Giuoco Piano",
    "e4 e5 Nf3 Nc6 Bc4 Nf6" to "Two Knights Defence",
    "e4 e5 Nf3 Nc6 d4" to "Scotch Game",
    "e4 e5 Nf3 Nc6 Nc3 Nf6" to "Four Knights Game",
    "e4 e5 Nf3 Nf6" to "Petrov's Defence",
    "e4 e5 Nf3 d6" to "Philidor Defence",
    "e4 e5 f4" to "King's Gambit",
    "e4 e5 Nc3" to "Vienna Game",
    "e4 e5 Bc4" to "Bishop's Opening",
    "e4 c5" to "Sicilian Defence",
    "e4 c5 c3" to "Sicilian: Alapin",
    "e4 c5 Nc3" to "Closed Sicilian",
    "e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 a6" to "Sicilian: Najdorf",
    "e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 g6" to "Sicilian: Dragon",
    "e4 e6" to "French Defence",
    "e4 c6" to "Caro-Kann Defence",
    "e4 d5" to "Scandinavian Defence",
    "e4 d6" to "Pirc Defence",
    "e4 g6" to "Modern Defence",
    "e4 Nf6" to "Alekhine's Defence",
    "d4" to "Queen's Pawn Game",
    "d4 d5 c4" to "Queen's Gambit",
    "d4 d5 c4 e6" to "Queen's Gambit Declined",
    "d4 d5 c4 dxc4" to "Queen's Gambit Accepted",
    "d4 d5 c4 c6" to "Slav Defence",
    "d4 d5 Bf4" to "London System",
    "d4 d5 Nf3 Nf6 Bf4" to "London System",
    "d4 Nf6 Bf4" to "London System",
    "d4 Nf6 c4 g6" to "King's Indian Defence",
    "d4 Nf6 c4 g6 Nc3 d5" to "Grünfeld Defence",
    "d4 Nf6 c4 e6 Nc3 Bb4" to "Nimzo-Indian Defence",
    "d4 Nf6 c4 e6 Nf3 b6" to "Queen's Indian Defence",
    "d4 Nf6 c4 e6 g3" to "Catalan Opening",
    "d4 Nf6 c4 c5" to "Benoni Defence",
    "d4 f5" to "Dutch Defence",
    "c4" to "English Opening",
    "Nf3" to "Réti Opening",
    "f4" to "Bird's Opening",
    "b3" to "Larsen's Opening",
    "g3" to "King's Fianchetto Opening",
).map { it.first.split(' ') to it.second }

fun openingName(sans: List<String>): String? {
    val moves = sans.take(10).map { it.trimEnd('+', '#', '!', '?') }
    return OPENINGS.filter { (line, _) -> moves.size >= line.size && moves.subList(0, line.size) == line }
        .maxByOrNull { it.first.size }?.second
}
