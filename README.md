# RESTOGEST PRO Backend

Backend Spring Boot 4 / Java 25 de RESTOGEST PRO. Ce dépôt est autonome et contient le contrat HTTP, les migrations Flyway MySQL et le profil de réplication cloud.

## Démarrage local

Prérequis : Java 25 et MySQL 8.4.

```powershell
$env:RESTOGEST_JWT_SECRET = '<secret-aléatoire-de-32-octets-minimum>'
.\mvnw.cmd spring-boot:run
```

Par défaut, l'application utilise `jdbc:mysql://127.0.0.1:3306/restogest_pro`, l'utilisateur `restogest` et le port HTTP `8443`. Les valeurs peuvent être remplacées avec `RESTOGEST_DB_URL`, `RESTOGEST_DB_USERNAME`, `RESTOGEST_DB_PASSWORD` et `RESTOGEST_PORT`.

Flyway applique automatiquement les migrations de `src/main/resources/db/migration`. Une migration déjà appliquée ne doit jamais être modifiée ; toute évolution utilise une nouvelle version `Vn__description.sql`.

## Tests et construction

```powershell
.\mvnw.cmd test
.\mvnw.cmd package
```

Le JAR produit est `target/restogest-backend-1.0.0.jar`.

## Blueprint Render avec MySQL Aiven

Le fichier `render.yaml` crée un service Docker en profil `cloud-replica`. Lors de la création du Blueprint, Render demande les trois valeurs Aiven non versionnées :

- `RESTOGEST_DB_URL` : URL JDBC MySQL Aiven, avec TLS, par exemple `jdbc:mysql://<hôte>:<port>/<base>?sslMode=REQUIRED&serverTimezone=UTC` ;
- `RESTOGEST_DB_USERNAME` ;
- `RESTOGEST_DB_PASSWORD`.

Render génère automatiquement `RESTOGEST_JWT_SECRET` et `RESTOGEST_SYNC_TOKEN`. Le token de synchronisation généré doit ensuite être copié dans `RESTOGEST_SYNC_TOKEN` sur le backend local qui envoie les événements au cloud.

Le profil cloud expose seulement la réception de synchronisation et la santé. Il n'autorise aucune écriture métier concurrente.
