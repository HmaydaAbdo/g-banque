# Pipeline CI et publication des images — guide d'exploitation

**Audience :** développeurs / exploitation. Règles générales : `conventions/ci-cd.md` et `conventions/testing.md`.

## Ce que fait la CI aujourd'hui

| Workflow | Déclencheur | Rôle |
|---|---|---|
| `ci.yml` — job `backend` | PR, push `main` | `mvn verify` : tests d'intégration (PostgreSQL 18 Testcontainers) + JaCoCo + couverture du code modifié |
| `ci.yml` — job `frontend` | PR, push `main` | Tests Karma + couverture (non bloquant temporairement), build de production |
| `ci.yml` — job `security` | PR, push `main` | gitleaks (secrets) + Trivy (dépendances, Dockerfile) |
| `ci.yml` — job `images` | après les trois précédents | Build des images, scan Trivy, taille ; push ghcr.io (privé) sur `main` |

Les rapports (JaCoCo, Karma, résumés de taille, couverture du code modifié) sont dans le **résumé du run** et dans les artefacts (14 jours).

## Mise en route (une seule fois)

1. **Publication** : la CI pousse sur GitHub Container Registry (`ghcr.io`) avec le jeton `GITHUB_TOKEN` du run
   (permission `packages: write` du job `images`) : aucun secret à créer. Les paquets restent **privés**.
2. **Téléchargements Docker Hub de la CI** (limite des pulls anonymes) : *Settings → Secrets and variables → Actions* :
   * *Variables* → `DOCKERHUB_USERNAME` = identifiant Docker Hub ;
   * *Secrets* → `DOCKERHUB_TOKEN` = un *Access Token* en lecture seule.
3. **Poste ou serveur qui récupère les images** : une connexion unique à `ghcr.io` avec un jeton ayant `read:packages`
   (`gh auth refresh -s read:packages` puis `gh auth token | docker login ghcr.io -u <compte> --password-stdin`).
4. **Protection de `main`** : indisponible sur un dépôt privé en offre gratuite (erreur 403). Règle : un lot cohérent = un commit sur `main` = un run de CI suivi jusqu'au vert (cf. `conventions/ci-cd.md`).
5. *Settings → Code security* : activer Dependabot alerts, Secret scanning et Push protection.

## Images publiées

* `ghcr.io/hmaydaabdo/gbanque-backend` et `ghcr.io/hmaydaabdo/gbanque-frontend` (privés), tags `latest` et `<sha du commit>`.
* Revenir à une version précédente = déployer le tag `<sha>` voulu.

## Vérifier localement comme la CI

```bash
# Backend (Docker requis pour Testcontainers)
cd Backend && mvn verify
# Frontend
cd Frontend && npm ci && npx ng test --watch=false --browsers=ChromeHeadlessCI --code-coverage
# Images
docker build -t gbanque-backend:test Backend && docker build -t gbanque-frontend:test Frontend
```

Docker Engine 29+ exige Testcontainers ≥ 1.21.4 (propriété `testcontainers.version` du `pom.xml`).

## Passage au déploiement continu (accès SSH au serveur)

Prévu dans un workflow `cd.yml` déclenché après `ci.yml` sur `main` : connexion SSH (clé dédiée, secret `SSH_PRIVATE_KEY`), `docker compose pull`, `docker compose up -d`, contrôle des healthchecks, retour arrière sur le tag précédent en cas d'échec. Prérequis : `docker-compose.yml` du serveur référençant les images ghcr.io (`image:` au lieu de `build:`), environnement GitHub `production` avec approbation manuelle.
