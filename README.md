# AGENDA — Smart Planner

Application Android de gestion du temps développée avec Kotlin et Jetpack Compose.

## Fonctionnalités disponibles
- Tableau de bord avec résumé du jour et des prochains événements
- Calendrier avec navigation par dates
- Création, modification et suppression d'activités
- Catégories : Personnel, Travail, Études, Famille, Réunion, Tâche et Santé
- Marquer une activité comme terminée
- Notes associées aux activités
- Sauvegarde locale persistante sur l'appareil
- Mode clair / mode sombre
- Navigation inférieure

## Compilation sur GitHub Actions
1. Créez un dépôt GitHub et téléversez le contenu de ce ZIP.
2. Placez les fichiers à la racine du dépôt (le dossier `.github/workflows` doit être conservé).
3. Ouvrez l'onglet **Actions**.
4. Lancez **Android APK** avec **Run workflow**, ou faites un push sur `main`.
5. À la fin du workflow, ouvrez l'exécution et téléchargez l'artefact **Agenda-debug-apk**.
6. Extrayez l'artefact : vous trouverez `app-debug.apk`, installable sur un appareil Android.

## Compilation locale
Prérequis : JDK 17 et Gradle 8.9.
À la racine du projet :
```bash
gradle assembleDebug
```
L'APK sera généré dans `app/build/outputs/apk/debug/app-debug.apk`.

## Configuration technique
- Android Gradle Plugin : 8.7.3
- Gradle : 8.9
- Kotlin : 2.0.21
- Compose BOM : 2024.12.01
- SDK compile / target : 35
- Minimum Android : 7.0 (API 24)

## Remarque
La première compilation nécessite une connexion Internet pour télécharger les dépendances Gradle et Android.
Les événements et notes sont stockés localement sur l'appareil. Cette version ne synchronise pas encore les données entre plusieurs appareils et n'inclut pas de notifications programmées.
