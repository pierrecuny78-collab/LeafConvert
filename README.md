# LeafConvert

Application Android Leaf en Kotlin et Jetpack Compose. Première version : outils locaux, interface française, données persistantes et icône Leaf. Compilation APK debug via GitHub Actions.

## Version 0.2.0
- 13 catégories, 88 unités : longueur, masse, volume, température, vitesse, données,
  surface, temps, énergie, puissance, pression, angle, consommation.
- Recherche d'unité, inversion, tableau dans toutes les unités, favoris, historique
  (ancien format relu exactement).
- Formats : bases, chiffres romains, Morse, Base64, couleurs, timestamp, coordonnées,
  fractions, texte/Unicode, pointures.
- Export/import JSON, thèmes, journal de crash. Distinct de LeafStats.

## Version 0.3.0 (deuxième passe)
- 19 catégories, 141 unités (+6 catégories : Force, Couple, Débit, Fréquence,
  Densité, Éclairement ; unités ajoutées dans les catégories existantes).
- 16 outils de formats (+ pourcentages, échelle, fuseaux horaires, César/ROT13,
  encodage URL, JSON formater/vérifier), outils récents et outil au hasard.
- Conversion en direct pendant la frappe, valeurs rapides, inversion qui reprend
  le résultat, recherche sans accents, historique cherchable/paginé/rechargeable.
- Mode calme, densité compacte. Export/import JSON v3, ancien historique relu exactement.
