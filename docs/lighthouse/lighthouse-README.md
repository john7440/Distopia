# Audit Lighthouse : accessibilité, bonnes pratiques et SEO

Ce dossier contient les rapports Lighthouse (HTML + JSON) mesurés avant et après les
corrections d'accessibilité, de SEO et de responsive.

- `avant/` : état initial
- `intermediaire/` : après les corrections de structure, d'accessibilité et de SEO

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
- Les pages connectées (`/my-reservations`, `/admin/*`) ne sont pas couvertes, car la ligne de commande
  ne gère pas l'authentification. Elles peuvent être auditées à la main via l'onglet Lighthouse de Chrome.

## Résultats (mobile / desktop)

| Page | Accessibilité | Best Practices | SEO |
|---|---|---|---|
| `/` | 80 / 80 → **100 / 100** | 93 / 96 → **100 / 100** | 83 / 83 → **100 / 100** |
| `/cinemas` | 75 / 75 → **100 / 100** | 93 / 96 → **100 / 100** | 83 / 83 → **100 / 100** |
| `/movies` | 80 / 80 → **100 / 100** | 89 / 93 → **100 / 100** | 83 / 83 → **100 / 100** |
| `/movie?id=1` | 75 / 75 → **100 / 100** | 89 / 93 → **96 / 96** | 83 / 83 → **100 / 100** |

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

À lancer sur la base de démonstration avec une clé TMDB, pour que l'accueil et les fiches aient les mêmes
contenus qu'aux audits précédents :

```bash
npx lighthouse http://localhost:8080/ --only-categories=accessibility,best-practices,seo --output=html --output=json --output-path=docs/lighthouse/apres/home-mobile
npx lighthouse http://localhost:8080/ --preset=desktop --only-categories=accessibility,best-practices,seo --output=html --output=json --output-path=docs/lighthouse/apres/home-desktop
```
Même commande pour `/cinemas`, `/movies` et `/movie?id=1`.  
Les pages connectées (`/my-reservations`, `/admin/*`) peuvent être auditées à la main dans l'onglet Lighthouse de Chrome.
