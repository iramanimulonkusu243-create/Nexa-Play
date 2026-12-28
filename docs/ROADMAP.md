# Feuille de route Nexa Play

## Étape 1 — Socle Android
- [x] Structure Gradle Kotlin
- [x] Application Compose et navigation initiale
- [ ] Compilation Android confirmée par CI
- [ ] Identité visuelle définitive

## Étape 2 — Bibliothèque locale
- [x] Lecture de la liste des vidéos avec MediaStore
- [x] Demande des permissions adaptées aux versions Android
- [x] Recherche par nom de fichier
- [x] Affichage de la durée et de la taille
- [x] Miniatures des vidéos avec solution de repli si elles ne sont pas disponibles
- [ ] Tri et filtres complémentaires
- [ ] Mieux gérer l'accès partiel aux médias Android 14+

## Étape 3 — Lecture
- [x] Intégration initiale Media3 / ExoPlayer
- [x] Lecture et pause via les commandes du lecteur
- [x] Barre de progression via les commandes du lecteur
- [x] Mode plein écran avec bascule paysage
- [ ] Gestes de luminosité et volume
- [ ] Sous-titres et sélection des pistes audio
- [ ] Reprise de lecture à la dernière position

## Étape 4 — Organisation
- [x] Favoris enregistrés durablement sur l'appareil
- [x] Historique local des 50 dernières vidéos ouvertes
- [ ] Reprise de lecture
- [ ] Listes personnelles

## Étape 5 — Qualité
- [x] Workflow GitHub Actions pour tests et compilation
- [ ] Tests unitaires et UI
- [ ] Accessibilité
- [ ] Optimisation mémoire et batterie
- [ ] Vérification des formats et erreurs de lecture

## Décisions produit à confirmer
La première base privilégie la lecture de fichiers présents sur le téléphone. Le streaming en ligne, les comptes, la publicité et les catalogues distants ne seront ajoutés qu'après définition des sources autorisées et des coûts d'exploitation.
