# Consignes pour Claude

- Dépôt de référence : https://github.com/j-dubreuil/BibleApp-Android (branche `main`). C'est la version Android de l'app du dépôt https://github.com/j-dubreuil/BibleApp-iOS (iPhone).
- Chaque modification du projet doit être commitée et poussée sur ce dépôt, sans attendre de demande explicite.
- Après chaque envoi, vérifier que la compilation GitHub Actions passe ; corriger sinon.
- Messages de commit en français, décrivant ce qui change.
- Ne jamais commiter la base générée (`*.sqlite`) : voir `.gitignore`.
- `app/src/main/assets/traditions.json` est une copie de `ios/Bible/traditions.json` du dépôt BibleApp-iOS : garder les deux identiques.
- Garder les fonctionnalités alignées avec l'app iPhone ; signaler à l'utilisateur toute différence.
- Le README.md est à tenir à jour quand une fonctionnalité ou une étape d'installation change.
