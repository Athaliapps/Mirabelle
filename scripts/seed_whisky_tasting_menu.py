#!/usr/bin/env python3
"""Seed the whisky tasting menu through the Mirabelle REST API."""

from __future__ import annotations

import argparse
import json
import os
import sys
from typing import Any
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


RECIPES: list[dict[str, Any]] = [
    {
        "id": "",
        "name": "Gougères au comté",
        "time": 35,
        "servings": 6,
        "rating": None,
        "image": None,
        "winePairingNotes": "Accord whisky : Glenmorangie 10.",
        "ingredients": [
            {"ingredientId": None, "qty": 25.0, "unit": "cl", "name": "eau"},
            {"ingredientId": None, "qty": 80.0, "unit": "g", "name": "beurre"},
            {"ingredientId": None, "qty": 150.0, "unit": "g", "name": "farine"},
            {"ingredientId": None, "qty": 4.0, "unit": "", "name": "oeufs"},
            {"ingredientId": None, "qty": 120.0, "unit": "g", "name": "comté râpé"},
            {"ingredientId": None, "qty": 1.0, "unit": "pincée", "name": "sel"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "poivre"},
            {"ingredientId": None, "qty": 1.0, "unit": "pincée", "name": "muscade"},
        ],
        "steps": [
            {"text": "Préchauffer le four à 200 °C.", "images": []},
            {
                "text": "Faire chauffer l'eau, le beurre et le sel dans une casserole.",
                "images": [],
            },
            {
                "text": "Quand le beurre est fondu, ajouter la farine d'un coup.",
                "images": [],
            },
            {
                "text": "Mélanger énergiquement jusqu'à ce que la pâte se détache des parois.",
                "images": [],
            },
            {
                "text": "Hors du feu, ajouter les oeufs un par un en mélangeant bien à chaque fois.",
                "images": [],
            },
            {
                "text": "Ajouter le comté râpé, le poivre et un peu de muscade.",
                "images": [],
            },
            {
                "text": "Former des petits tas sur une plaque couverte de papier cuisson.",
                "images": [],
            },
            {
                "text": "Enfourner 20 à 25 min sans ouvrir le four pendant la cuisson.",
                "images": [],
            },
            {
                "text": "Réchauffer 5 min à 160 °C si les gougères ont été préparées quelques heures avant.",
                "images": [],
            },
        ],
    },
    {
        "id": "",
        "name": "Saumon fumé, crème citronnée",
        "time": 15,
        "servings": 6,
        "rating": None,
        "image": None,
        "winePairingNotes": "Accord whisky : Glenmorangie 10 ou Balvenie DoubleWood 12. Eviter de trop citronner pour ne pas durcir la perception du whisky.",
        "ingredients": [
            {"ingredientId": None, "qty": 8.0, "unit": "tranches", "name": "saumon fumé"},
            {"ingredientId": None, "qty": 20.0, "unit": "cl", "name": "crème fraîche épaisse"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "citron jaune"},
            {"ingredientId": None, "qty": 1.0, "unit": "bouquet", "name": "aneth ou ciboulette"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "poivre"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "pain de seigle, blinis ou pain grillé"},
        ],
        "steps": [
            {
                "text": "Mélanger la crème avec le zeste d'un demi-citron.",
                "images": [],
            },
            {
                "text": "Ajouter quelques gouttes de jus de citron, du poivre et de l'aneth.",
                "images": [],
            },
            {
                "text": "Servir le saumon sur pain grillé ou blinis avec une petite cuillère de crème.",
                "images": [],
            },
        ],
    },
    {
        "id": "",
        "name": "Velouté de potimarron, chips de lard fumé, crème au poivre",
        "time": 60,
        "servings": 6,
        "rating": None,
        "image": None,
        "winePairingNotes": "Accord whisky : Auchentoshan Three Wood ou Balvenie DoubleWood 12. Essai possible avec Talisker 10 pour faire ressortir le côté fumé.",
        "ingredients": [
            {"ingredientId": None, "qty": 1.2, "unit": "kg", "name": "potimarron"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "oignon"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "blanc de poireau"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "pomme de terre"},
            {"ingredientId": None, "qty": 1.0, "unit": "l", "name": "bouillon de volaille ou de légumes"},
            {"ingredientId": None, "qty": 20.0, "unit": "cl", "name": "crème liquide entière"},
            {"ingredientId": None, "qty": 12.0, "unit": "tranches", "name": "lard fumé"},
            {"ingredientId": None, "qty": 20.0, "unit": "g", "name": "beurre"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "sel"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "poivre noir"},
            {"ingredientId": None, "qty": 1.0, "unit": "pincée", "name": "muscade"},
        ],
        "steps": [
            {
                "text": "Laver le potimarron, garder la peau si elle est fine, retirer les graines et le couper en cubes.",
                "images": [],
            },
            {
                "text": "Emincer l'oignon et le poireau.",
                "images": [],
            },
            {
                "text": "Dans une cocotte, faire revenir l'oignon et le poireau avec le beurre pendant 5 min.",
                "images": [],
            },
            {
                "text": "Ajouter le potimarron et la pomme de terre, puis couvrir avec le bouillon.",
                "images": [],
            },
            {
                "text": "Cuire 25 à 30 min, jusqu'à ce que le potimarron soit tendre.",
                "images": [],
            },
            {
                "text": "Mixer très finement, ajouter 10 cl de crème, puis ajuster sel, poivre et muscade.",
                "images": [],
            },
            {
                "text": "Pour les chips de lard, poser les tranches entre deux feuilles de papier cuisson et ajouter une deuxième plaque par-dessus.",
                "images": [],
            },
            {
                "text": "Enfourner le lard à 180 °C pendant 12 à 15 min, puis égoutter sur papier absorbant.",
                "images": [],
            },
            {
                "text": "Monter légèrement les 10 cl de crème restante, sans aller jusqu'à une chantilly ferme, puis ajouter beaucoup de poivre noir.",
                "images": [],
            },
            {
                "text": "Servir le velouté avec une cuillère de crème au poivre et 1 ou 2 chips de lard.",
                "images": [],
            },
        ],
    },
    {
        "id": "",
        "name": "Magret de canard au miel et poivre, purée de patate douce, carottes rôties",
        "time": 90,
        "servings": 6,
        "rating": None,
        "image": None,
        "winePairingNotes": "Accord whisky : Balvenie DoubleWood 12, puis Maker's Mark en comparaison.",
        "ingredients": [
            {"ingredientId": None, "qty": 3.0, "unit": "", "name": "magrets de canard"},
            {"ingredientId": None, "qty": 2.0, "unit": "", "name": "échalotes"},
            {"ingredientId": None, "qty": 3.0, "unit": "c. à soupe", "name": "miel"},
            {"ingredientId": None, "qty": 8.0, "unit": "cl", "name": "vinaigre balsamique"},
            {"ingredientId": None, "qty": 15.0, "unit": "cl", "name": "fond de veau ou bouillon corsé"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "poivre noir"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "sel"},
            {"ingredientId": None, "qty": 1.2, "unit": "kg", "name": "patates douces"},
            {"ingredientId": None, "qty": 30.0, "unit": "g", "name": "beurre"},
            {"ingredientId": None, "qty": 15.0, "unit": "cl", "name": "crème ou lait"},
            {"ingredientId": None, "qty": 1.0, "unit": "pincée", "name": "muscade ou quatre-épices"},
            {"ingredientId": None, "qty": 1.0, "unit": "kg", "name": "carottes"},
            {"ingredientId": None, "qty": 2.0, "unit": "c. à soupe", "name": "huile d'olive"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "thym ou romarin"},
        ],
        "steps": [
            {
                "text": "Préchauffer le four à 190 °C pour les carottes.",
                "images": [],
            },
            {
                "text": "Couper les carottes en deux dans la longueur, mélanger avec huile d'olive, 1 c. à soupe de miel, sel, poivre et thym.",
                "images": [],
            },
            {
                "text": "Enfourner les carottes 35 à 45 min en remuant à mi-cuisson.",
                "images": [],
            },
            {
                "text": "Eplucher et couper les patates douces, puis les cuire dans l'eau salée 15 à 20 min.",
                "images": [],
            },
            {
                "text": "Egoutter les patates douces, les écraser avec le beurre et la crème, puis assaisonner avec sel, poivre et muscade ou quatre-épices.",
                "images": [],
            },
            {
                "text": "Quadriller la peau des magrets sans couper la chair, puis saler et poivrer.",
                "images": [],
            },
            {
                "text": "Déposer les magrets côté peau dans une poêle froide, chauffer à feu moyen et laisser fondre le gras 8 à 10 min en retirant l'excès de gras.",
                "images": [],
            },
            {
                "text": "Retourner les magrets côté chair et cuire 3 à 5 min selon la cuisson voulue.",
                "images": [],
            },
            {
                "text": "Réserver les magrets sous papier aluminium 10 min. Pour une cuisson rosée, viser environ 54 à 56 °C à coeur avant repos.",
                "images": [],
            },
            {
                "text": "Dans la même poêle, retirer presque tout le gras et faire revenir les échalotes ciselées.",
                "images": [],
            },
            {
                "text": "Ajouter 2 c. à soupe de miel, le vinaigre balsamique et le fond de veau, puis réduire jusqu'à obtenir une sauce nappante.",
                "images": [],
            },
            {
                "text": "Poivrer généreusement la sauce à la fin et servir avec la purée de patate douce et les carottes rôties.",
                "images": [],
            },
        ],
    },
    {
        "id": "",
        "name": "Plateau de fromages pour Talisker 10",
        "time": 10,
        "servings": 6,
        "rating": None,
        "image": None,
        "winePairingNotes": "Accord whisky : Talisker 10. Le duo cheddar affiné + comté répond bien au profil maritime et fumé. Eviter noix, noisettes, amandes et pains aux fruits à coque en cas d'allergie.",
        "ingredients": [
            {"ingredientId": None, "qty": 300.0, "unit": "g", "name": "comté 18 à 24 mois"},
            {"ingredientId": None, "qty": 300.0, "unit": "g", "name": "cheddar affiné"},
            {"ingredientId": None, "qty": 250.0, "unit": "g", "name": "fourme d'Ambert"},
            {"ingredientId": None, "qty": 1.0, "unit": "", "name": "pain de campagne"},
            {"ingredientId": None, "qty": 300.0, "unit": "g", "name": "raisins frais ou poire en tranches"},
        ],
        "steps": [
            {
                "text": "Sortir les fromages à l'avance pour les servir à température ambiante.",
                "images": [],
            },
            {
                "text": "Disposer comté, cheddar affiné et bleu doux avec pain de campagne et raisins frais ou poire.",
                "images": [],
            },
            {
                "text": "Eviter noix, noisettes, amandes et pains aux fruits à coque pour le convive allergique.",
                "images": [],
            },
        ],
    },
    {
        "id": "",
        "name": "Fondant chocolat noir au whisky",
        "time": 35,
        "servings": 6,
        "rating": None,
        "image": None,
        "winePairingNotes": "Accord whisky : Laphroaig 10 pour les curieux, Maker's Mark pour les autres. Mieux vaut garder le whisky léger dans le dessert et tester une micro-gorgée à côté.",
        "ingredients": [
            {"ingredientId": None, "qty": 200.0, "unit": "g", "name": "chocolat noir 65 à 70 %"},
            {"ingredientId": None, "qty": 150.0, "unit": "g", "name": "beurre"},
            {"ingredientId": None, "qty": 120.0, "unit": "g", "name": "sucre"},
            {"ingredientId": None, "qty": 4.0, "unit": "", "name": "oeufs"},
            {"ingredientId": None, "qty": 50.0, "unit": "g", "name": "farine"},
            {"ingredientId": None, "qty": 3.0, "unit": "cl", "name": "whisky"},
            {"ingredientId": None, "qty": 1.0, "unit": "pincée", "name": "sel"},
        ],
        "steps": [
            {"text": "Préchauffer le four à 180 °C.", "images": []},
            {
                "text": "Faire fondre le chocolat et le beurre au bain-marie ou doucement au micro-ondes.",
                "images": [],
            },
            {"text": "Ajouter le sucre.", "images": []},
            {"text": "Incorporer les oeufs un par un.", "images": []},
            {"text": "Ajouter la farine et la pincée de sel.", "images": []},
            {
                "text": "Ajouter 2 à 3 cl de whisky si tu veux parfumer légèrement le gâteau.",
                "images": [],
            },
            {"text": "Verser dans un moule beurré.", "images": []},
            {
                "text": "Cuire 16 à 20 min selon la texture souhaitée.",
                "images": [],
            },
        ],
    },
]


DRINKS: list[dict[str, Any]] = [
    {
        "id": "",
        "name": "The Original 10 Years Old",
        "producer": "Glenmorangie",
        "category": "whiskey",
        "origin": "Highlands, Ecosse",
        "abv": 40.0,
        "rating": None,
        "pairings": "Gougères au comté; saumon fumé, crème citronnée.",
        "notes": "Profil fruité, vanillé et floral, utile en ouverture de dégustation.",
        "image": None,
    },
    {
        "id": "",
        "name": "DoubleWood 12 Years Old",
        "producer": "The Balvenie",
        "category": "whiskey",
        "origin": "Speyside, Ecosse",
        "abv": 40.0,
        "rating": None,
        "pairings": "Saumon fumé; velouté de potimarron; magret de canard au miel et poivre.",
        "notes": "Rondeur maltée, miel, vanille et épices douces.",
        "image": None,
    },
    {
        "id": "",
        "name": "Three Wood",
        "producer": "Auchentoshan",
        "category": "whiskey",
        "origin": "Lowlands, Ecosse",
        "abv": 43.0,
        "rating": None,
        "pairings": "Velouté de potimarron, chips de lard fumé, crème au poivre.",
        "notes": "Triple distillation et élevage marqué par le bois, intéressant sur les textures crémeuses.",
        "image": None,
    },
    {
        "id": "",
        "name": "10 Years Old",
        "producer": "Talisker",
        "category": "whiskey",
        "origin": "Ile de Skye, Ecosse",
        "abv": 45.8,
        "rating": None,
        "pairings": "Velouté de potimarron fumé; plateau de fromages, surtout cheddar affiné et comté.",
        "notes": "Profil maritime, poivré et fumé.",
        "image": None,
    },
    {
        "id": "",
        "name": "Kentucky Straight Bourbon",
        "producer": "Maker's Mark",
        "category": "whiskey",
        "origin": "Kentucky, Etats-Unis",
        "abv": 45.0,
        "rating": None,
        "pairings": "Magret de canard au miel et poivre; fondant chocolat noir.",
        "notes": "Bourbon rond, vanillé et caramélisé, à comparer avec Balvenie sur le plat principal.",
        "image": None,
    },
    {
        "id": "",
        "name": "10 Years Old",
        "producer": "Laphroaig",
        "category": "whiskey",
        "origin": "Islay, Ecosse",
        "abv": 40.0,
        "rating": None,
        "pairings": "Fondant chocolat noir au whisky.",
        "notes": "Tourbé, iodé et médicinal; à servir en option pour les curieux avec le chocolat noir.",
        "image": None,
    },
]


def get_json(base_url: str, path: str) -> Any:
    request = Request(
        f"{base_url.rstrip('/')}{path}",
        headers={"Accept": "application/json"},
        method="GET",
    )
    with urlopen(request, timeout=10) as response:
        return json.loads(response.read().decode("utf-8"))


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


def normalized(value: str) -> str:
    return " ".join(value.casefold().split())


def drink_key(drink: dict[str, Any]) -> tuple[str, str]:
    return normalized(drink["producer"]), normalized(drink["name"])


def print_dry_run(recipes: list[dict[str, Any]], drinks: list[dict[str, Any]]) -> None:
    print(json.dumps({"recipes": recipes, "drinks": drinks}, indent=2, ensure_ascii=False))


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--base-url",
        default=os.environ.get("MIRABELLE_API_BASE_URL", "http://localhost:8081"),
        help="Mirabelle API base URL. Defaults to MIRABELLE_API_BASE_URL or http://localhost:8081.",
    )
    parser.add_argument(
        "--force-duplicates",
        action="store_true",
        help="Create the menu even when matching recipe or drink names already exist.",
    )
    parser.add_argument("--dry-run", action="store_true", help="Print payloads without posting.")
    return parser.parse_args()


def main() -> int:
    args = parse_args()

    if args.dry_run:
        print_dry_run(RECIPES, DRINKS)
        return 0

    try:
        existing_recipe_names: set[str] = set()
        existing_drink_keys: set[tuple[str, str]] = set()

        if not args.force_duplicates:
            existing_recipe_names = {
                normalized(recipe["name"]) for recipe in get_json(args.base_url, "/api/recipes")
            }
            existing_drink_keys = {
                drink_key(drink) for drink in get_json(args.base_url, "/api/drinks")
            }

        for recipe in RECIPES:
            if normalized(recipe["name"]) in existing_recipe_names:
                print(f"Skipped recipe: {recipe['name']} already exists")
                continue
            created = post_json(args.base_url, "/api/recipes", recipe)
            print(f"Created recipe: {created['name']} ({created['id']})")

        for drink in DRINKS:
            if drink_key(drink) in existing_drink_keys:
                print(f"Skipped drink: {drink['producer']} {drink['name']} already exists")
                continue
            created = post_json(args.base_url, "/api/drinks", drink)
            print(f"Created drink: {created['producer']} {created['name']} ({created['id']})")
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
