# Publication sur Google Play – PositiveActu

Identité publique : **Aurélien Riché** – **positiveactu.contact@proton.me**.
Aucune autre information personnelle dans la fiche (pas d'adresse ni de téléphone).

---

## 1. Clé de signature (une seule fois)

La clé d'envoi (« upload key ») signe chaque version envoyée sur Play. **Si elle est
perdue, il faut demander une réinitialisation à Google** : sauvegardez le fichier `.jks`
et ses mots de passe hors du PC (gestionnaire de mots de passe + clé USB, par exemple).

Depuis la racine du projet :

```
keytool -genkeypair -v -keystore ../positiveactu-upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
```

- Le nom demandé (`CN`) peut être « Aurélien Riché » ; laissez vides l'organisation,
  la ville et le pays si vous ne voulez pas les renseigner (ils ne sont pas publiés).
- Copiez `keystore.properties.example` en `keystore.properties` et remplissez les mots
  de passe. Ce fichier, comme le `.jks`, est ignoré par git : ne le versionnez jamais.

Dans la Play Console, gardez **la signature d'application par Google Play** (proposée par défaut) :
Google conserve la clé de signature finale, votre clé ne sert qu'à l'envoi.

## 2. Construire le paquet

```
./gradlew :app:bundleRelease
```

Fichier produit : `app/build/outputs/bundle/release/app-release.aab`.
Envoyez l'AAB, pas l'APK : Play ne livre à chaque téléphone que sa propre architecture
(environ 20 Mo au lieu de 66 Mo, à cause de la bibliothèque de traduction ML Kit).

À chaque nouvelle version : incrémentez `versionCode` (et `versionName`) dans
`app/build.gradle.kts`.

## 3. Politique de confidentialité (URL obligatoire)

Hébergez `docs/privacy-policy.html` sur une URL publique, par exemple :
- **GitHub Pages** : dépôt public contenant le dossier `docs/`, puis Settings → Pages →
  branche `main`, dossier `/docs`. URL : `https://<compte>.github.io/<dépôt>/privacy-policy.html`.
- ou tout hébergement statique gratuit (Netlify, Cloudflare Pages…).

Après toute modification de `app/src/main/res/values/legal.xml` :
`python tools/generate_privacy_policy.py`, puis republiez le fichier.

## 4. Fiche du Play Store

**Nom de l'application** (30 caractères max) :
> PositiveActu

**Description courte** (80 caractères max) :
> Les bonnes nouvelles du jour, en France et ailleurs, dans un fil simple.

**Description complète** :

> Envie de commencer la journée sur une note positive ? PositiveActu rassemble les
> bonnes nouvelles publiées par des médias spécialisés dans l'actualité positive :
> initiatives solidaires, écologie, sciences, santé, inspiration…
>
> ◆ Un fil vertical, une actualité par écran : faites défiler, lisez, partagez.
> ◆ Des catégories pour aller à l'essentiel : Initiatives, Écologie & Société, Sciences, Inspiration…
> ◆ Près de chez vous : choisissez votre ville et les nouvelles qui en parlent remontent en tête.
> ◆ Flash 5 : les cinq actualités du moment, et si vous le souhaitez une notification chaque matin vers 8 h.
> ◆ Favoris : gardez les articles qui vous ont plu.
> ◆ Ouvert sur le monde : les bonnes nouvelles en anglais sont traduites en français directement sur votre téléphone, avec le texte original à portée de main.
> ◆ Lecture hors connexion des derniers articles chargés.
>
> Chaque article cite sa source et renvoie vers le site de l'éditeur pour la lecture complète.
>
> Respect de votre vie privée : pas de compte, pas de publicité, pas de mesure d'audience.
> Vos favoris et réglages restent sur votre téléphone.
>
> Sources : POSITIVR, L'Optimisme, Le Média Positif, Actualité Positive, Good News Network.
> PositiveActu est une application indépendante, sans lien avec ces médias.
>
> Une question, une suggestion ? positiveactu.contact@proton.me

**Catégorie** : Actualités et magazines. **Tags** : actualités, bonnes nouvelles.
**Coordonnées** : e-mail `positiveactu.contact@proton.me` ; site web et téléphone facultatifs, à laisser vides.

**Éléments graphiques** :
- Icône 512 × 512 : `store/play_store_icon_512.png` (déjà prête).
- Image de présentation 1024 × 500 : à créer.
- Captures d'écran téléphone (2 minimum, 8 au plus) : fil, détail d'un article traduit,
  Flash 5, choix de la ville, favoris.

## 5. Contenu de l'application (questionnaires de la Play Console)

**Publicités** : non.

**Accès à l'application** : toutes les fonctionnalités sont accessibles sans identifiants.

**Classification du contenu** (questionnaire IARC) : catégorie « Référence, actualités ou
éducation » ; répondre non à la violence, la sexualité, les jeux d'argent, etc. Pas
d'échange entre utilisateurs, pas d'achats. Résultat attendu : tout public (PEGI 3).

**Public cible** : 13 ans et plus (choisir des tranches d'âge incluant des moins de 13 ans
impose les règles « Familles »). L'appli ne vise pas spécifiquement les enfants.

**Application d'actualités** : oui. La Play Console demande alors de déclarer les sources
et de fournir une page de contact ; renseignez l'adresse e-mail ci-dessus et l'URL de la
politique de confidentialité.

**Sécurité des données** (Data safety) :

| Question | Réponse |
|---|---|
| L'appli collecte-t-elle ou partage-t-elle des données utilisateur des types requis ? | **Oui** (position approximative, voir ci-dessous) |
| Toutes les données sont-elles chiffrées en transit ? | **Oui** (toutes les connexions sont en HTTPS) |
| Les utilisateurs peuvent-ils demander la suppression des données ? | Pas de compte ni de serveur : répondre selon le formulaire (« les données ne sont pas conservées par le développeur ») |

Types de données :

| Type | Collectée | Partagée | Détail à déclarer |
|---|---|---|---|
| **Position approximative** | Oui | Non | Facultative (l'utilisateur peut choisir une ville). Finalité : *Fonctionnalité de l'appli* (personnalisation locale). Traitement éphémère : non. |
| Diagnostics / performances de l'appli | Oui | Non | Statistiques techniques envoyées par la bibliothèque Google ML Kit. Finalité : *Analyse* (fournie par Google pour son SDK). Facultative : non. |
| Position précise, données personnelles, messages, photos, contacts, historique de navigation, identifiants | **Non** | **Non** | — |

Notes :
- Selon les règles de Google, les données traitées **uniquement sur l'appareil** ne sont pas
  « collectées ». La position est déclarée parce que le géocodeur Android envoie les
  coordonnées approximatives à Google pour obtenir le nom de la ville.
- Les favoris, la ville et le cache restent sur l'appareil : rien à déclarer.
- Le texte des articles traduits n'est pas envoyé (traduction ML Kit sur l'appareil).

## 6. Avant la publication

- **Good News Network** : comme pour les autres sources, l'appli n'affiche qu'un extrait
  (aucune source n'a `requiresPartnerAuthorization = true`), mais cet extrait est **traduit** :
  une traduction est une œuvre dérivée, qui demande en principe l'accord de l'éditeur.
  Écrivez à GNN depuis positiveactu.contact@proton.me avant la mise en production ; sans
  accord, passez `isEnabled = false` sur la source dans `NewsDataSource.kt`.
- Faites d'abord un **test interne**, puis un test fermé si la Console l'exige : les
  comptes développeur personnels créés récemment doivent faire tester l'appli par
  12 testeurs pendant 14 jours avant la production.
- Testez le paquet signé sur un vrai téléphone (fil, article traduit, Flash 5, ville).
