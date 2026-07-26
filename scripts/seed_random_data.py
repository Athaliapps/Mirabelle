#!/usr/bin/env python3
"""Generate a few random Mirabelle recipes and wines through the REST API."""

from __future__ import annotations

import argparse
import json
import os
import random
import sys
from typing import Any
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


RECIPE_PROTEINS = [
    "Chicken",
    "Salmon",
    "Lentil",
    "Mushroom",
    "Chickpea",
    "Pork",
    "Cauliflower",
    "Shrimp",
]
RECIPE_STYLES = [
    "Lemon Herb",
    "Smoky Paprika",
    "Garlic Butter",
    "Tomato Basil",
    "Miso Ginger",
    "Harissa",
    "Honey Mustard",
    "Coconut Curry",
]
RECIPE_BASES = [
    "Rice",
    "Polenta",
    "Pasta",
    "Roasted Potatoes",
    "Couscous",
    "Beans",
    "Greens",
]

INGREDIENTS = [
    ("olive oil", 2.0, "tbsp"),
    ("garlic", 3.0, "cloves"),
    ("onion", 1.0, ""),
    ("butter", 40.0, "g"),
    ("cherry tomatoes", 250.0, "g"),
    ("parsley", 1.0, "bunch"),
    ("lemon", 1.0, ""),
    ("stock", 300.0, "ml"),
    ("cream", 120.0, "ml"),
    ("parmesan", 60.0, "g"),
    ("smoked paprika", 1.0, "tsp"),
    ("sea salt", 1.0, "tsp"),
    ("black pepper", 0.5, "tsp"),
    ("rice", 240.0, "g"),
    ("pasta", 320.0, "g"),
    ("potatoes", 700.0, "g"),
    ("baby spinach", 120.0, "g"),
]

WINE_TYPES: dict[str, list[str]] = {
    "red": ["#7a1818", "#8b2232", "#6b1a1a"],
    "white": ["#c9a961", "#d4b45c", "#c9b35c"],
    "rose": ["#e8a0a0", "#d4a0a0"],
    "sparkling": ["#e0c882", "#c9a961"],
}
WINE_REGIONS = [
    ("Alsace", "France"),
    ("Bordeaux", "France"),
    ("Burgundy", "France"),
    ("Champagne", "France"),
    ("Tuscany", "Italy"),
    ("Rioja", "Spain"),
    ("Mosel", "Germany"),
    ("Willamette Valley", "USA"),
]
WINE_PRODUCERS = [
    "Domaine des Tilleuls",
    "Maison Clairval",
    "Chateau Mirande",
    "Cantina Valsera",
    "Bodega Altamira",
    "Weingut Rosenfeld",
    "North Slope Cellars",
]
WINE_CUVEE_WORDS = [
    "Reserve",
    "Vieilles Vignes",
    "Les Pierres",
    "Clos du Matin",
    "Grand Selection",
    "Estate",
    "Les Amandiers",
]


def recipe_payload() -> dict[str, Any]:
    protein = random.choice(RECIPE_PROTEINS)
    style = random.choice(RECIPE_STYLES)
    base = random.choice(RECIPE_BASES)
    name = f"{style} {protein} with {base}"

    base_ingredient = (protein.lower(), random.choice([250.0, 400.0, 600.0]), "g")
    selected = [base_ingredient, *random.sample(INGREDIENTS, k=random.randint(4, 7))]

    ingredients = [
        {
            "ingredientId": None,
            "qty": qty,
            "unit": unit,
            "name": ingredient_name,
        }
        for ingredient_name, qty, unit in selected
    ]

    steps = [
        {"text": f"Prep the {protein.lower()} and gather the remaining ingredients.", "images": []},
        {"text": f"Cook the aromatics, then add the {style.lower()} seasonings.", "images": []},
        {"text": f"Fold in the {base.lower()} and simmer until everything is tender.", "images": []},
        {"text": "Taste, adjust seasoning, and serve warm.", "images": []},
    ]

    return {
        "id": "",
        "name": name,
        "time": random.choice([20, 25, 30, 35, 45, 60]),
        "servings": random.choice([2, 3, 4, 6]),
        "image": None,
        "ingredients": ingredients,
        "steps": steps,
    }


def wine_payload() -> dict[str, Any]:
    wine_type = random.choice(list(WINE_TYPES))
    region, country = random.choice(WINE_REGIONS)
    producer = random.choice(WINE_PRODUCERS)
    cuvee = random.choice(WINE_CUVEE_WORDS)
    vintage = random.choice(["NV", *[str(year) for year in range(2016, 2025)]])

    return {
        "id": "",
        "name": f"{cuvee} {region} {vintage}",
        "producer": producer,
        "region": region,
        "country": country,
        "type": wine_type,
        "vintage": vintage,
        "rating": random.randint(1, 5),
        "color": random.choice(WINE_TYPES[wine_type]),
        "organo": {
            "acidity": random.randint(1, 5),
            "tannin": 0 if wine_type in {"white", "sparkling"} else random.randint(1, 5),
            "body": random.randint(1, 5),
            "fruit": random.randint(1, 5),
            "finish": random.randint(1, 5),
        },
        "nose": random.choice(
            [
                "Citrus peel, orchard fruit, and wet stone.",
                "Black cherry, cedar, and dried herbs.",
                "Strawberry, rose petal, and white pepper.",
                "Brioche, lemon curd, and toasted almond.",
            ]
        ),
        "palate": random.choice(
            [
                "Bright, balanced, and clean on the finish.",
                "Supple fruit with gentle spice and fine texture.",
                "Fresh and savory with a mineral edge.",
                "Round, generous, and quietly structured.",
            ]
        ),
        "pairings": random.choice(
            [
                "Roast chicken, grilled vegetables, soft cheeses.",
                "Mushroom pasta, lentil stew, aged comte.",
                "Seafood, citrus salads, salty snacks.",
                "Lamb, tomato sauces, charcuterie.",
            ]
        ),
        "notes": "Generated sample bottle for development and UI testing.",
        "image": None,
    }


def post_json(base_url: str, path: str, payload: dict[str, Any]) -> dict[str, Any]:
    body = json.dumps(payload).encode("utf-8")
    request = Request(
        f"{base_url.rstrip('/')}{path}",
        data=body,
        headers={"Content-Type": "application/json", "Accept": "application/json"},
        method="POST",
    )
    with urlopen(request, timeout=10) as response:
        return json.loads(response.read().decode("utf-8"))


def print_dry_run(recipes: list[dict[str, Any]], wines: list[dict[str, Any]]) -> None:
    print(json.dumps({"recipes": recipes, "wines": wines}, indent=2, ensure_ascii=False))


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--base-url",
        default=os.environ.get("MIRABELLE_API_BASE_URL", "http://localhost:8081"),
        help="Mirabelle API base URL. Defaults to MIRABELLE_API_BASE_URL or http://localhost:8081.",
    )
    parser.add_argument("--recipes", type=int, default=5, help="Number of recipes to create.")
    parser.add_argument("--wines", type=int, default=5, help="Number of wines to create.")
    parser.add_argument("--seed", type=int, default=None, help="Optional random seed.")
    parser.add_argument("--dry-run", action="store_true", help="Print payloads without posting.")
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    if args.recipes < 0 or args.wines < 0:
        print("Recipe and wine counts must be zero or greater.", file=sys.stderr)
        return 2

    if args.seed is not None:
        random.seed(args.seed)

    recipes = [recipe_payload() for _ in range(args.recipes)]
    wines = [wine_payload() for _ in range(args.wines)]

    if args.dry_run:
        print_dry_run(recipes, wines)
        return 0

    try:
        for recipe in recipes:
            created = post_json(args.base_url, "/api/recipes", recipe)
            print(f"Created recipe: {created['name']} ({created['id']})")

        for wine in wines:
            created = post_json(args.base_url, "/api/wines", wine)
            print(f"Created wine: {created['name']} ({created['id']})")
    except HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        print(f"HTTP {error.code}: {detail}", file=sys.stderr)
        return 1
    except URLError as error:
        print(f"Could not reach {args.base_url}: {error.reason}", file=sys.stderr)
        return 1

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
