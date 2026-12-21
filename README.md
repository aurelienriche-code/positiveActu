# PositiveActu

Application Android qui présente un fil d'actualités exclusivement positives, à partir des flux RSS de médias spécialisés.

## Fonctionnalités

- Un fil vertical, une actualité par écran.
- Filtres par catégorie, par source et favoris.
- Actualités proches de vous : choix d'une ville ou position approximative (facultative).
- Flash 5 : les cinq actualités du moment, avec une notification facultative à l'heure de votre choix.
- Lecture hors connexion des derniers articles chargés.
- Pas de compte, pas de publicité, pas de mesure d'audience : les données restent sur le téléphone.

## Sources

POSITIVR, L'Optimisme, Le Média Positif, Actualité Positive.
Les articles restent la propriété de leurs éditeurs : l'application en affiche le titre, un extrait et un lien vers l'article original (droit de courte citation). PositiveActu est indépendante de ces médias.

## Télécharger

L'APK signé de chaque version est disponible dans les [releases GitHub](https://github.com/aurelienriche-code/positiveActu/releases) (Android 7.0 ou plus récent).
La version GitHub et celle du Play Store ne sont pas signées avec la même clé : pour passer de l'une à l'autre, désinstallez d'abord l'application (les favoris seront perdus).

## Compiler

Prérequis : Android Studio (ou le SDK Android) et un JDK récent.

```
./gradlew :app:assembleDebug        # APK de test
./gradlew :app:testDebugUnitTest    # tests unitaires
./gradlew :app:bundleRelease        # paquet pour Google Play
```

La version release est signée avec une clé locale : copiez `keystore.properties.example` en `keystore.properties` et renseignez-le. Ces fichiers et la clé ne sont jamais versionnés.

## Confidentialité

Politique de confidentialité : https://aurelienriche-code.github.io/positiveActu/privacy-policy.html
(source : [`docs/privacy-policy.html`](docs/privacy-policy.html), identique à l'écran « À propos » de l'application).

## Contact

Aurélien Riché – positiveactu.contact@proton.me

## Licence

GNU GPL v3 – voir [LICENSE](LICENSE).
