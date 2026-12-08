# Audit Lighthouse : accessibilité, bonnes pratiques et SEO

Ce dossier contient les rapports Lighthouse (HTML + JSON) mesurés avant et après les
corrections d'accessibilité, de SEO et de responsive.

- `avant/` : état initial
- `intermediaire/` : après les corrections de structure, d'accessibilité et de SEO
- `apres/` : audit final, après la façade YouTube et le thème sombre

## Méthode

| Élément | Choix |
|---|---|
| Outil | Lighthouse en ligne de commande (Chrome headless) |
| Cible | application en local (`http://localhost:8080`), base de démonstration |
| Pages | `/`, `/cinemas`, `/movies`, `/movie?id=1` (pages publiques) |
| Profils | mobile (par défaut) et desktop (`--preset=desktop`) |
| Catégories | Accessibility, Best Practices, SEO |

Choix de périmètre :
- La catégorie **Performance** n'est pas mesurée : le serveur de développement n'utilise ni cache ni
  compression, les scores ne seraient pas représentatifs d'une mise en production.
- Les pages connectées (`/my-reservations`, `/admin/*`) ne sont pas couvertes par Lighthouse, car la ligne de
  commande ne gère pas l'authentification. Elles sont couvertes par l'audit axe-core ci-dessous.

## Résultats (mobile / desktop)

Avant → intermédiaire → **final** :

| Page | Accessibilité | Best Practices | SEO |
|---|---|---|---|
| `/` | 80 / 80 → 100 / 100 → **100 / 100** | 93 / 96 → 100 / 100 → **100 / 100** | 83 / 83 → 100 / 100 → **100 / 100** |
| `/cinemas` | 75 / 75 → 100 / 100 → **96 / 96** * | 93 / 96 → 100 / 100 → **100 / 100** | 83 / 83 → 100 / 100 → **100 / 100** |
| `/movies` | 80 / 80 → 100 / 100 → **97 / 97** * | 89 / 93 → 100 / 100 → **100 / 100** | 83 / 83 → 100 / 100 → **100 / 100** |
| `/movie?id=1` | 75 / 75 → 100 / 100 → **100 / 100** | 89 / 93 → 96 / 96 → **100 / 100** | 83 / 83 → 100 / 100 → **100 / 100** |

\* L'audit final a été lancé avec le **thème sombre** (préférence du système), alors que les audits précédents
utilisaient le thème clair. Il a révélé un contraste insuffisant (3.7:1 au lieu de 4.5:1) sur les boutons
`btn-outline-secondary` (« Itinéraire », « Site web », tri des films) posés sur les cartes sombres.
**Corrigé depuis** dans `layout.css` : en thème sombre, ces boutons prennent la couleur atténuée du thème
(`--dp-muted`, contraste 7.8:1). Les rapports `apres/` sont conservés tels quels comme trace de la détection.

## Corrections apportées

| Problème détecté | Correction |
|---|---|
| Absence de `<meta name="viewport">` (échecs `viewport` et `font-size` en mobile) | Balise viewport ajoutée au layout |
| Pas de meta description | Description par défaut dans le layout |
| `robots.txt` invalide (les URL inconnues étaient redirigées en 302 vers l'accueil) | `robots.txt` statique, et réponse HTTP 404 avec page dédiée à la place de la redirection |
| Affiches déformées (`image-aspect-ratio`) | Bootstrap CSS aligné sur la version du JS (5.3.2), cadre d'affiche au ratio 2:3 |
| Boutons et liens sans nom accessible (`button-name`, `link-name`) | `aria-label` sur les boutons et liens composés d'une icône seule, icônes décoratives en `aria-hidden` |
| Contrastes insuffisants dans le pied de page (`color-contrast`) | Variables de couleur Bootstrap 5.3 avec `data-bs-theme="dark"` sur le footer |
| Lien reconnaissable uniquement par sa couleur (`link-in-text-block`) | Lien souligné |
| Niveaux de titres sautés (`heading-order`) | Hiérarchie `h1` / `h2` / `h3` rétablie, apparence conservée par les classes `.h2` à `.h5` |
| Cookie tiers de l'iframe YouTube | Intégration via `www.youtube-nocookie.com` (voir limite ci-dessous) |

## Fiche film : bande-annonce YouTube

Lors de l'audit intermédiaire, l'audit `inspector-issues` signalait, sur `/movie?id=…`, un cookie tiers déposé
par l'iframe YouTube de la bande-annonce, malgré l'usage du domaine `youtube-nocookie.com` (Best Practices 96).

**Correction apportée depuis** : une « façade » (`fragments/trailer-player.html` + `js/trailer-facade.js`).
La fiche affiche une image de la galerie TMDB avec un bouton « Lire la bande-annonce » ; l'iframe
`youtube-nocookie.com` n'est créée qu'au clic. Aucune requête n'est envoyée à YouTube avant l'action de
l'utilisateur, ce qui supprime le cookie tiers et répond aussi à l'exigence RGPD (voir la page
« Politique de confidentialité » du site).

## Audit final (`apres/`)

Lancé sur la base de démonstration avec une clé TMDB, pour que l'accueil et les fiches aient les mêmes
contenus qu'aux audits précédents :

```bash
npx lighthouse http://localhost:8080/ --only-categories=accessibility,best-practices,seo --output=html --output=json --output-path=docs/lighthouse/apres/home-mobile
npx lighthouse http://localhost:8080/ --preset=desktop --only-categories=accessibility,best-practices,seo --output=html --output=json --output-path=docs/lighthouse/apres/home-desktop
```
Même commande pour `/cinemas`, `/movies` et `/movie?id=1`.

## Audit global axe-core (décembre 2026)

Lighthouse ne voit pas les pages connectées. Un second audit a donc été mené avec **axe-core** (le moteur
d'accessibilité utilisé par Lighthouse), piloté par Playwright pour se connecter et ouvrir les modales.

| Paramètre | Valeur |
|---|---|
| Règles | WCAG 2.0, 2.1 et 2.2, niveaux A et AA, plus les « bonnes pratiques » axe |
| Écrans | 35 : accueil, cinémas, films, fiche film (avec et sans cinéma choisi), mentions légales, confidentialité, 404, modales connexion et inscription, menu mobile, mes réservations, 403, les 5 pages admin et toutes leurs modales (ajout et modification) |
| Variantes | thème clair et sombre, ordinateur (1440 px) et mobile (390 px) |
| Contrôles complémentaires | largeur 320 px sans défilement horizontal, un seul `h1`, `lang="fr"`, lien d'évitement, focus visible au clavier, titre de page |

**Résultat : 0 erreur WCAG**, après les corrections suivantes :

| Problème détecté | Critère | Correction |
|---|---|---|
| Bouton « Annuler » des modales admin trop pâle en thème clair (4,0:1) | 1.4.3 | Gris plus foncé dans le pied de modale (`admin.css`) |
| Texte `<code>` de la politique de confidentialité trop clair (4,1:1) | 1.4.3 | `--bs-code-color` plus foncé en thème clair (`layout.css`) |
| Titre de film long qui débordait de l'écran à 320 px | 1.4.10 | `overflow-wrap: anywhere` et césure sur `.movie-title` |
| Titres d'onglet de formats différents | 2.4.2 | Format unique « Distopia — Page » |

Limites : la fiche d'un film TMDB non importé (`/movie/tmdb/{id}`) dépend de l'API TMDB et n'a pas été
auditée dans cet environnement ; aucun test n'a été fait avec un lecteur d'écran réel (NVDA, VoiceOver).
