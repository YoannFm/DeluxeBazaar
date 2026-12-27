# Changements par rapport à la version officielle

Version modifiée par YoannFM en décembre 2026, non officielle et sans lien avec SedatTR.

Base : [DeluxeBazaar](https://github.com/sedatcakmak/DeluxeBazaar), commit `4960481`. Licence GPL-3.0, comme l'original.

## Profils (NovaProfil)

- Chaque profil a ses propres ordres d'achat et de vente.
- Le mode du profil peut bloquer le bazaar, avec un message configurable (`blocked_by_profile_mode`).
- L'échange entre ses propres profils est autorisé ou non avec `profiles.trade_between_own_profiles`.
- La suppression d'un profil supprime ses ordres, sans remboursement. Ce qui est perdu est écrit dans les logs.
- Sans NovaProfil, les ordres restent liés au joueur.

## Accès par PNJ

- Par défaut, toutes les commandes `/bazaar` demandent la nouvelle permission `deluxebazaar.access.bypass` (OP par défaut). Les joueurs passent par un PNJ.
- Ce réglage se change dans `permissions.player_commands.command`. Voir le [README](README.md#npc-only-access).