package com.mirabelle.app.ui.wine

internal val ManualAiExpectedJsonShape =
    """
    {
      "name": null,
      "producer": null,
      "region": null,
      "country": null,
      "type": null,
      "vintage": null,
      "organo": {
        "acidity": null,
        "tannin": null,
        "body": null,
        "fruit": null,
        "finish": null
      },
      "nose": null,
      "palate": null,
      "pairings": null,
      "notes": null,
      "confidence": 0.0,
      "warnings": []
    }
    """
        .trimIndent()
