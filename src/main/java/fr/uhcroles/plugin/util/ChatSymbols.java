package fr.uhcroles.plugin.util;

/**
 * Symboles compatibles Minecraft 1.8.8 (police vanilla sans resource pack).
 *
 * Caractères supportés par la police Minecraft par défaut :
 *   ♥ ♦ ♣ ♠  (jeu de cartes, U+2660-U+2665)
 *   ☠        (crâne, U+2620)
 *   → ← ↑ ↓  (flèches basiques)
 *   ► ◄       (pointeurs)
 *   •         (puce)
 *   █ ▓ ▒ ░   (blocs d'ombrage)
 *   ♪ ♫       (musique)
 *   ─ ━ │ ┃ ┌ ┐ └ ┘ ├ ┤ ┬ ┴ ┼ (box-drawing simple)
 *   ═ ║ ╔ ╗ ╚ ╝ ╠ ╣ ╦ ╩ ╬ (box-drawing double)
 *   ■ □       (carrés pleins/vides depuis police Unicode)
 *   ☺ ☻       (smileys)
 *   ♀ ♂       (genre)
 *   § pour les codes couleurs Minecraft
 *
 * Symboles NON supportés sur 1.8.8 vanilla (remplacés ci-dessous) :
 *   ★ ☆ ❤ ❆ ⚔ ⚡ ✔ ✖ ✘ ● ○ ◈ ⬢ ⬬ ✦ ✪ ⚙ ⟳ ⛞ ⚑ ♛ ⚿ ⛍ ➜ ➥ ▶
 */
public final class ChatSymbols {

    private ChatSymbols() {}

    public static final String STAR        = "♦";       // ★ remplacé par diamant
    public static final String STAR_EMPTY  = "◇";       // ☆ remplacé par diamant creux
    public static final String HEART       = "♥";       // ❤ → ♥ (compatible)
    public static final String DIAMOND     = "♦";       // ❆ → ♦
    public static final String SKULL       = "☠";       // OK
    public static final String SWORDS      = "♠";       // ⚔ → ♠ (compatible)
    public static final String BOLT        = "♣";       // ⚡ → ♣
    public static final String ARROW_R     = "►";       // ▶ → ► (compatible)
    public static final String ARROW_L     = "◄";       // OK
    public static final String ARROW_UP    = "↑";       // OK
    public static final String ARROW_DOWN  = "↓";       // OK
    public static final String CHECK       = "♦";       // ✔ → ♦
    public static final String CROSS       = "†";       // ✖ → † (dagger, compatible)
    public static final String X_MARK      = "×";       // ✘ → × (multiplication, compatible)
    public static final String BLOCK       = "█";       // ▬ → █
    public static final String CIRCLE      = "♥";       // ● → ♥
    public static final String CIRCLE_EMPTY = "○";      // ○ (peut marcher selon police)
    public static final String RHOMBUS     = "◆";       // ◈ → ◆
    public static final String HEXAGON     = "▬";       // ⬢ → ▬ (alternatif)
    public static final String OVAL        = "●";       // ⬬ → ● (peut marcher parfois)
    public static final String DOT         = "•";       // OK
    public static final String SEPARATOR   = "═";       // ┃ remplacé par ═ (double ligne, compatible)
    public static final String LEFT_BAR    = "═";       // ╺ → ═
    public static final String RIGHT_BAR   = "═";       // ╻ → ═
    public static final String ARROW_RIGHT = "→";       // ➜ → → (compatible)
    public static final String ARROW_DROP  = "↓";       // ➥ → ↓
    public static final String SMALL_STAR  = "♦";       // ✦ → ♦
    public static final String CIRCLED_STAR = "♥";      // ✪ → ♥
    public static final String GEAR        = "⚙";       // ⚙ — essayé, souvent pas supporté
    public static final String RELOAD      = "↻";       // ⟳ → ↻ (peut marcher)
    public static final String SHIELD      = "■";       // ⛞ → ■
    public static final String FLAG        = "†";       // ⚑ → †
    public static final String CROWN       = "♔";       // ♛ → ♔ (U+2654, peut marcher)
    public static final String KEY         = "♦";       // ⚿ → ♦
    public static final String LOCK        = "█";       // ⛍ → █
    public static final String M_PLAY      = "►";       // ▶ → ► (compatible)
    public static final String M_STOP      = "■";       // OK

    // Symboles supplémentaires compatibles
    public static final String CHECK_MARK  = "✓";       // ✓ (U+2713, peut marcher)
    public static final String CROSS_MARK  = "✗";       // ✗ (U+2717, peut marcher)
    public static final String STAR_SOLID  = "★";       // ★ (U+2605, souvent OK dans polices étendues)

    // Puces et séparateurs compatibles
    public static final String BULLET      = "•";
    public static final String DASH        = "─";
    public static final String DOUBLE_DASH = "═";
    public static final String ARROW       = "→";

    // Icones de statut (combinaisons couleurs Minecraft)
    public static final String STATUS_ON   = "§a●";     // Allumé / disponible
    public static final String STATUS_OFF  = "§c●";     // Éteint / indisponible
    public static final String STATUS_CD   = "§e●";     // En recharge
}
