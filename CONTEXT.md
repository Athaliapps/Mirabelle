# Mirabelle

Mirabelle is a kitchen, drinks, dinner-planning, and shopping-list app. This context defines the domain language used across recipes, wines, drinks, cocktails, dinners, shopping, and imports.

## Language

**Media**:
Images stored by Mirabelle and owned by a single domain record such as one recipe, wine, drink, or cocktail. Media excludes temporary picked files, external source URLs, static UI assets, and placeholder illustrations.
_Avoid_: Catalog media, picture, photo, image when discussing ownership or lifecycle rules

**Archive**:
A portable Mirabelle data package containing domain records and Media for export, import, or restore. An Archive is one package and one user action even when it contains many domains; it may be merged into existing data or used to replace local data.
_Avoid_: Backup when discussing the file format or import/export logic

**Recipe JSON-LD Export**:
A standards-friendly recipe representation for exchanging recipes with other tools. It is an export format, not a complete Mirabelle backup; Mirabelle-specific data may be attached as extensions when the export is inside an Archive.
_Avoid_: Backup when discussing schema.org recipe JSON-LD
