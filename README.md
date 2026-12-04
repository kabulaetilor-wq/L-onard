# Python Plus

Interface en **Jetpack Compose** (Material 3), sans fichiers XML de mise en page ; la zone de saisie du code reste un EditText natif pour un clavier fiable.

Éditeur et interpréteur Python pour Android, écrit en Kotlin avec [Chaquopy](https://chaquo.com/chaquopy/) (Python 3.11 embarqué).
Tout se compile avec GitHub Actions : aucun ordinateur n'est nécessaire.

## Fonctions

- **Code** : éditeur avec onglets, numéros de ligne, coloration syntaxique, retour à la ligne, fermeture automatique, indentation automatique, autocomplétion, analyse du code (erreurs et avertissements), annuler/rétablir, rechercher/remplacer.
- **Bibliothèques scientifiques** : NumPy, pandas et Matplotlib (les graphiques s'affichent sous la sortie à la fin du script).
- **Exécution** : écran de sortie plein écran, `input()` en direct, bouton Arrêter, délai maximal optionnel.
- **Fichiers** : dossiers, recherche, renommer, dupliquer, déplacer, partager, supprimer, **importer et exporter** (sélecteur Android, zip pour un dossier). Un `.py` peut aussi être ouvert depuis un gestionnaire de fichiers.
- **Console** : session Python interactive `>>>` ou shell Android (`ls`, `cat`, `cd`...).
- **Graphismes** : `turtle`, `pygame` et `tkinter` réimplémentés pour Android (sous-ensembles) : le dessin s'affiche au-dessus de la console, les touches de l'écran deviennent des clics.
- **Outils** : installation de paquets pur Python depuis PyPI, extraits de code, variables du dernier script.
- **Réglages** : éditeur, thèmes (Nuit, Charbon, Clair), couleurs d'accent, exécution.

## Compiler

1. Envoyer `PythonPlus.zip` à la racine du dépôt (le workflow le décompresse).
2. Lancer le workflow **Build APK** (onglet Actions).
3. Télécharger l'APK dans les *Artifacts* de l'exécution.

## Limites connues

- Les autres paquets natifs doivent être ajoutés à la compilation (`pip { install(...) }` dans `app/build.gradle.kts`). Si numpy/pandas/matplotlib ne s'installent pas, le workflow compile une version légère sans eux.
- Kivy n'est pas pris en charge. `pygame` : pas de clavier, d'images ni de rotation ; `tkinter` : pas de Text, Listbox, Scale, Toplevel ; `turtle` : pas de `undo` ni de formes personnalisées.
- Le shell lance chaque commande séparément (pas de terminal interactif : pas de vim/nano).
- Le bouton Arrêter ne peut pas interrompre du code natif (calculs numpy lourds).

## Structure

- `app/src/main/java/com/pythonplus/` : écrans et logique (Kotlin).
- `app/src/main/python/runner.py` : exécution des scripts et de la console.
- `tools/gen_icons.py` : génère les icônes vectorielles pendant la compilation.
- Polices Manrope et JetBrains Mono (SIL OFL 1.1) : téléchargées pendant la compilation.
