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

## Limite connue acceptée : fiche film, Best Practices 96

L'audit `inspector-issues` signale, sur `/movie?id=…`, un cookie tiers déposé par l'iframe YouTube de la
bande-annonce. Il persiste malgré l'usage du domaine `youtube-nocookie.com` (mode de confidentialité
renforcée de YouTube).

**Solution complète possible** : une « façade », c'est-à-dire n'insérer l'iframe qu'au clic de l'utilisateur
sur un bouton « Lire la bande-annonce ». Aucune requête vers un service tiers n'est alors émise avant cette
action, ce qui donnerait 100.

**Choix retenu** : conserver l'iframe chargée avec la page. Avec la façade, l'aperçu de la vidéo n'est plus
visible à l'arrivée sur la fiche, ce qui dégrade l'expérience visuelle. Le compromis est accepté pour des
raisons esthétiques, au prix d'un point sur un seul audit.

**Conséquence à connaître** : une requête vers un service tiers (YouTube) est effectuée à l'affichage de la
fiche d'un film ayant une bande-annonce. Une conformité RGPD stricte nécessiterait soit la façade, soit le
recueil préalable du consentement de l'utilisateur.

**Pistes d'amélioration** : façade avec vignette de la vidéo (l'aperçu est conservé, mais une image est
alors demandée à un domaine de Google), ou bandeau de consentement.
