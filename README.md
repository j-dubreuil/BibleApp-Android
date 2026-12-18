# App Bible — version Android

Version Android de l'app Bible, en **Kotlin et Jetpack Compose**. Elle reprend les mêmes fonctionnalités que l'app iPhone (dépôt [BibleApp](https://github.com/j-dubreuil/BibleApp-iOS)) :

- **Accueil**, ouvert au lancement : verset du jour (le même pour tous ce jour-là, dans la traduction choisie ; copie et partage), reprise de la lecture, recherche directe, récit commun du jour, accès aux traditions, à la frise, aux canons et à l'explication Bible, Torah et Coran.
- **Apparence** inspirée des manuscrits enluminés, comme l'app iPhone et la version web : barres bleu lapis, ouverture de chapitre avec grand numéro et initiale dorée, numéros de verset en rouge dans la marge, liens vers le chapitre précédent et suivant par leur nom. Mode sombre automatique.
- **Lecture** en français (Louis Segond), anglais (World English Bible) et latin (Vulgate), avec navigation par livre et chapitre, taille du texte réglable et reprise de la dernière position.
- **Recherche** plein texte qui ignore les accents, les ligatures et les voyelles hébraïques et arabes, avec recherche par expression exacte entre guillemets.
- **Récits communs** avec la Torah (hébreu, JPS 1917) et le Coran (arabe, Pickthall) :
  - 40 thèmes, chacun avec l'époque racontée et l'époque de mise par écrit des textes ;
  - un écran d'explication à la première ouverture ;
  - la recherche par noms propres.
- **Traditions chrétiennes** : 12 fiches, dont une catégorie à part pour les deux groupes dont l'appartenance au christianisme est débattue, une frise chronologique (christianisme, judaïsme et islam : textes et séparations, filtrable) et l'explication des canons. Les livres deutérocanoniques sont signalés dans la liste des livres, et les Psaumes indiquent leur numéro dans l'autre numérotation.

Tout fonctionne hors ligne.

## Installer l'app sur un téléphone Android

Chaque version publiée est sur la page **[Releases](https://github.com/j-dubreuil/BibleApp-Android/releases)** du dépôt, avec un fichier `Bible-vX.Y.apk` prêt à installer (la base des textes est incluse) :

1. Sur le téléphone, ouvrez la page Releases et téléchargez le fichier `.apk` de la dernière version.
2. Ouvrez le fichier téléchargé. Android demande d'autoriser l'installation d'applications depuis le navigateur ou le gestionnaire de fichiers : acceptez pour cette source.
3. Touchez **Installer**, puis ouvrez l'app **Bible**.

Cet APK est signé avec une clé de test : il convient pour essayer l'app, pas pour Google Play, qui demandera une clé de signature propre.

Pour publier une nouvelle version : dans l'onglet **Releases** du dépôt, choisissez *Draft a new release*, créez l'étiquette (ex. `v1.1`), collez les notes (voir `notes-de-version/`) et publiez. Le workflow `.github/workflows/release.yml` construit alors la base, compile l'APK et le joint à la version (compter une dizaine de minutes).

## Les données : partagées avec l'app iPhone

L'app Android lit **exactement la même base `bible.sqlite`** que l'app iPhone. Cette base contient les traductions, les récits communs et les noms propres. Elle se construit avec le script du dépôt BibleApp-iOS :

1. Suivez l'**étape 1 du README de [BibleApp](https://github.com/j-dubreuil/BibleApp-iOS)** : télécharger les textes, puis lancer `python3 build_bible_db.py translations.json bible.sqlite`.
2. Copiez le fichier `bible.sqlite` obtenu dans **`app/src/main/assets/`** de ce dépôt.

Le fichier n'est pas versionné, car il pèse plusieurs dizaines de Mo. L'app le copie dans son stockage interne au premier lancement, puis à chaque mise à jour.

Les fiches des traditions sont dans `app/src/main/assets/traditions.json`. C'est **une copie** du fichier `ios/Bible/traditions.json` du dépôt BibleApp-iOS : quand on corrige l'un, il faut recopier l'autre.

> Le SQLite fourni par Android ne contient pas FTS5, le moteur de recherche plein texte utilisé par la base. L'app embarque donc son propre SQLite (`androidx.sqlite:sqlite-bundled`), qui le contient.

## Ouvrir le projet

1. Installez [Android Studio](https://developer.android.com/studio) (version récente).
2. *File › Open* : choisissez le dossier de ce dépôt. Android Studio télécharge Gradle et les dépendances.
3. Copiez `bible.sqlite` dans `app/src/main/assets/` (voir plus haut).
4. Lancez l'app sur un émulateur ou un téléphone (bouton ▶).

Avant de publier sur Google Play, remplacez l'identifiant provisoire `io.github.jdubreuil.bible` (`applicationId` dans `app/build.gradle.kts`) par le vôtre. Il est définitif une fois l'app publiée.

## Compilation automatique sur GitHub

À chaque envoi sur la branche `main`, GitHub compile l'app (`.github/workflows/build.yml`). Le résultat est visible dans l'onglet **Actions** : une coche verte si tout compile, une croix rouge avec les erreurs sinon. L'APK de debug est téléchargeable avec chaque exécution (« bible-debug-apk »).

Cet APK ne contient pas `bible.sqlite` : il s'ouvre donc sur le message « Bible indisponible ». C'est normal.

## Organisation du code

```
app/src/main/
  assets/
    traditions.json             fiches des traditions (copie de celle du dépôt BibleApp-iOS)
    bible.sqlite                à copier ici (non versionné)
  java/io/github/jdubreuil/bible/
    MainActivity.kt             point d'entrée
    BibleViewModel.kt           état de l'app : traduction, position, sélection, récits communs, noms propres
    Home.kt                     verset et récit commun du jour
    data/
      Models.kt                 types : Translation, Book, Passage, Parallel…
      BibleDatabase.kt          accès à bible.sqlite (SQLite intégré, avec FTS5) et installation de la base
      TextTools.kt              recherche (normalisation), versification hébraïque, Psaumes, époques de rédaction
      Traditions.kt             lecture de traditions.json
    ui/
      AppRoot.kt                onglets, navigation, composants communs
      Theme.kt                  couleurs (lapis, or, rubrique), thème Material, initiale dorée
  res/mipmap-anydpi-v26/        icône adaptative (fond lapis, livre ouvert doré, version monochrome)
      HomeScreen.kt             onglet Accueil
      ReaderScreens.kt          lecteur, sélection de versets, livres et chapitres
      SearchScreen.kt           recherche dans la Bible
      SharedStoriesScreens.kt   récits en commun, recherche par mots, thèmes, explication, sources
      TraditionsScreens.kt      traditions, fiche, frise, canons
```

Chaque fichier Kotlin correspond à un ou plusieurs fichiers Swift de l'app iPhone, avec les mêmes noms de fonctions quand c'est possible. Une évolution se reporte ainsi facilement d'une app à l'autre.

## Points à connaître

- **Textes à faire relire** : les 40 thèmes des récits communs, les époques de rédaction et les 12 fiches des traditions sont de ma rédaction. Ils doivent être relus avant publication, comme indiqué dans le dépôt BibleApp.
- **Licence de la traduction anglaise du Coran** : le fichier Pickthall de Tanzil est réservé à un usage non commercial (voir le README de BibleApp).
- **Google Play** exige de cibler une version récente d'Android : vérifiez `targetSdk` dans `app/build.gradle.kts` au moment de publier.
