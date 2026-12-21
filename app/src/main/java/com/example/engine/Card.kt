package com.example.engine

/**
 * Pure Kotlin card model for Thulla (Bhabhi). Zero Android imports.
 */
enum class Suit(val symbol: String, val displayName: String, val isRed: Boolean, val sortOrder: Int) {
    SPADES("♠", "Spades", false, 0),
    HEARTS("♥", "Hearts", true, 1),
    CLUBS("♣", "Clubs", false, 2),
    DIAMONDS("♦", "Diamonds", true, 3)
}

enum class Rank(val value: Int, val label: String) {
    TWO(2, "2"),
    THREE(3, "3"),
    FOUR(4, "4"),
    FIVE(5, "5"),
    SIX(6, "6"),
    SEVEN(7, "7"),
    EIGHT(8, "8"),
    NINE(9, "9"),
    TEN(10, "10"),
    JACK(11, "J"),
    QUEEN(12, "Q"),
    KING(13, "K"),
    ACE(14, "A")
}

data class Card(val suit: Suit, val rank: Rank) : Comparable<Card> {
    val id: String get() = "${rank.label}${suit.symbol}"

    override fun compareTo(other: Card): Int {
        val suitCmp = suit.sortOrder.compareTo(other.suit.sortOrder)
        return if (suitCmp != 0) suitCmp else rank.value.compareTo(other.rank.value)
    }

    override fun toString(): String = id

    companion object {
        val ACE_OF_SPADES = Card(Suit.SPADES, Rank.ACE)

        fun standardDeck(): List<Card> = buildList(52) {
            for (suit in Suit.entries) {
                for (rank in Rank.entries) {
                    add(Card(suit, rank))
                }
            }
        }
    }
}
