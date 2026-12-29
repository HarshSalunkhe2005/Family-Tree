# Family Tree

A Windows app that draws your family tree and tells you what any two people are to each other, in English, Hindi and Marathi.

Ask what Om is to Ravi and it answers "Cousin", "Mamera Bhai (ममेरा भाई)" or "Mame Bhau (मामे भाऊ)", then spells it out: *Om is Ravi's mother's brother's son.*

**Download:** [latest release](https://github.com/HarshSalunkhe2005/Family-Tree/releases/latest). Run the `.msi`. Windows may warn that the publisher is unknown, because the installer is not signed.

## What it does

- Draws the whole family, including both sides of a marriage. Drag to move, scroll to zoom, click a knot to fold a branch away.
- Names relations, and highlights the path between the two people.
- Adds parents, spouses, brothers, sisters and children from a person's panel.
- Lists everyone in a table you can filter and sort.
- Undoes and redoes any change (Ctrl+Z, Ctrl+Y). Ctrl+F searches, Ctrl+N adds a person.
- Saves the tree as a picture, or as a JSON file to share. Files from version 1 open as they are.

## Your data

Everything is in the `Family Tree` folder in your user folder: `family.json`, and the last 20 backups. The app has no network code. The files are not encrypted, so treat them like any other private document.

A damaged file is never overwritten. The app puts it aside, opens the newest good backup and tells you.

## Limits

- A person has one spouse at a time, and a child belongs to both. Remarriage and step-children cannot be recorded.
- Ages are not stored, so Hindi shows "Chacha / Tau" where the word depends on who is older.
- Distant relatives without a common name in Hindi or Marathi show "Rishtedar" or "Natevaik". The spelled-out line below is still exact.

## Build it

Needs JDK 21.

```sh
./gradlew run          # start the app
./gradlew test         # unit and interface tests
./gradlew packageMsi   # installer, in build/compose/binaries
```

Set `FAMILY_TREE_FOLDER` to use a different data folder while developing.

Written in Kotlin with Compose Multiplatform. `core` holds the model, file format, relation names and layout, with no interface code. `ui` draws it.

Fonts: Yatra One and Mukta, under the SIL Open Font License (in `src/main/resources/fonts`).
