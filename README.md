# Carpooling Platform - API REST sécurisée

API REST Spring Boot de gestion d'une plateforme de covoiturage multi-étapes.
Elle permet aux conducteurs de publier des trajets avec des points d'arrêt, aux passagers
de rechercher des trajets et aux passagers de réserver un segment entre deux points.

## État du projet

- API REST avec Spring Boot, Spring Data JPA et PostgreSQL
- Gestion des conducteurs, passagers, véhicules, trajets, points d'arrêt et réservations
- **Phase Basic Auth en cours d'intégration**
- `Utilisateur`, Spring Security, BCrypt, `/api/auth/**` et les contrôles d'accès doivent encore être
  ajoutés au code lorsque cette liste n'apparaît pas dans l'arborescence du projet

Cette documentation décrit la cible de la phase de sécurisation ainsi que l'état attendu après
son implémentation. Elle ne doit pas être utilisée pour annoncer une protection qui n'est pas
encore présente dans le code.

## Fonctionnalités métier

- Gestion des conducteurs et des passagers
- Gestion des véhicules associés à un conducteur
- Publication de trajets avec des points d'arrêt ordonnés
- Recherche de trajets par ville de départ, ville d'arrivée et date
- Réservation d'un segment entre deux points d'arrêt
- Calcul du prix à partir de la différence des prix du segment
- Contrôle de la disponibilité des places
- Finalisation et annulation des trajets
- Annulation des réservations dans les règles métier
- Persistance PostgreSQL avec JPA

## Architecture technique

```text
src/main/java/org/carpooling/platform
├── controller/
├── dto/
│   ├── request/
│   └── response/
├── entity/
├── enums/
├── mapper/
├── repository/
├── service/
│   └── impl/
├── exception/
└── CarpoolingPlatformApplication.java
```

### Technologies

- Java 17
- Spring Boot 4.1.2
- Spring Web MVC
- Spring Data JPA
- Spring Validation
- PostgreSQL
- Lombok
- MapStruct
- Maven
- **À intégrer : Spring Security et BCrypt**

## Prérequis

- JDK 17 ou supérieur
- Maven 3.9 ou supérieur
- PostgreSQL
- Une base de données nommée `carpooling`
- Postman ou cURL

## Configuration PostgreSQL

Configurer la connexion dans `src/main/resources/application.properties` :

```properties
spring.application.name=CarpoolingPlatform
spring.datasource.url=jdbc:postgresql://localhost:5432/carpooling
spring.datasource.username=postgres
spring.datasource.password=<mot-de-passe-local>
spring.datasource.driver-class-name=org.postgresql.Driver

spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
```

Ne jamais publier le mot de passe PostgreSQL ou un mot de passe applicatif dans Git.

## Installation et lancement

```bash
./mvnw clean install
./mvnw spring-boot:run
```

Avec Maven directement :

```bash
mvn clean install
mvn spring-boot:run
```

L'application démarre normalement sur `http://localhost:8080`.

# Sécurisation avec Spring Security

## Objectif

Cette phase remplace les anciens enregistrements directs des conducteurs et passagers par
une inscription authentifiable :

- Création d'une entité `Utilisateur`
- Mot de passe haché avec BCrypt
- Rôle `CONDUCTEUR` ou `PASSAGER` attribué automatiquement côté serveur
- Chargement des utilisateurs depuis PostgreSQL
- Authentification HTTP Basic
- Protection de toutes les API métier
- CSRF désactivé pour une API REST stateless

Aucun mécanisme de session, JWT, OAuth2, Docker ou CI/CD n'est requis dans cette phase.

## Modèle d'authentification cible

```text
Utilisateur
├── id
├── email (unique)
├── password (haché BCrypt)
├── role (CONDUCTEUR ou PASSAGER)
├── conducteurId (optionnel)
└── passagerId (optionnel)
```

La relation doit relier l'utilisateur au profil conducteur ou passager correspondant.
Le client ne fournit jamais le rôle dans le corps de la requête.

![Diagramme UML actuel](Diagram/Croisii.png)

Le diagramme UML doit être mis à jour lors de l'ajout de l'entité `Utilisateur` et de ses
relations.

## Configuration cible

### Dépendance Maven

La dépendance suivante devra être ajoutée au `pom.xml` :

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
```

### Configuration Spring

La configuration moderne consiste à déclarer un bean `SecurityFilterChain` :

```java
@Bean
SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
        .csrf(csrf -> csrf.disable())
        .cors(cors -> {})
        .sessionManagement(session ->
            session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/auth/**", "/swagger-ui/**", "/v3/api-docs/**")
                .permitAll()
            .anyRequest().authenticated())
        .httpBasic(Customizer.withDefaults());

    return http.build();
}
```

Les classes `WebSecurityConfigurerAdapter` ne doivent pas être utilisées : elles appartiennent
à l'ancien modèle de configuration.

### BCrypt

```java
@Bean
PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}
```

À l'inscription :

```java
String passwordHash = passwordEncoder.encode(rawPassword);
```

À l'authentification :

```java
passwordEncoder.matches(rawPassword, storedPasswordHash);
```

BCrypt ajoute automatiquement un sel unique. Le résultat contient l'algorithme, les paramètres
et le sel. Les mots de passe ne doivent jamais être stockés ou renvoyés en clair.

## Inscription

### Conducteur

```http
POST /api/auth/register/conducteur
Content-Type: application/json

{
  "lastName": "Durand",
  "firstName": "Marie",
  "email": "marie@example.com",
  "password": "MotDePasse123!",
  "phone": "0600000001",
  "licenseNumber": "LIC-12345"
}
```

### Passager

```http
POST /api/auth/register/passager
Content-Type: application/json

{
  "lastName": "Martin",
  "firstName": "Paul",
  "email": "paul@example.com",
  "password": "MotDePasse123!",
  "phone": "0600000002"
}
```

Règles d'inscription :

- Tous les champs obligatoires doivent être présents
- Email unique
- Mot de passe d'au moins 8 caractères
- Hachage BCrypt avant l'enregistrement
- Rôle affecté automatiquement
- Rôle non accepté comme champ privilégié provenant du client
- Mot de passe absent de toute réponse API
- Email déjà utilisé : `409 Conflict`
- Champs manquants ou invalides : `400 Bad Request`
- Inscription réussie : `201 Created`

# Routes publiques et protégées

## Routes publiques

- `POST /api/auth/register/conducteur`
- `POST /api/auth/register/passager`
- Swagger UI : `/swagger-ui/**`
- Documentation OpenAPI : `/v3/api-docs/**`

Les routes `/api/auth/**` restent accessibles sans authentification.

## Routes protégées

Toutes les routes suivantes exigent une authentification Basic valide :

| Ressource | Préfixe |
|---|---|
| Conducteurs | `/api/drivers/**` |
| Passagers | `/api/passengers/**` |
| Véhicules | `/api/vehicles/**` |
| Trajets | `/api/trips/**` |
| Réservations | `/api/bookings/**` |

Les anciens `POST /api/drivers` et `POST /api/passengers` ne doivent plus servir
pour créer des comptes avec mot de passe. Ils peuvent devenir des opérations métier
protégées après séparation complète entre `Utilisateur` et profil métier.

# HTTP Basic Authentication

## Format du header

```text
Authorization: Basic <base64(email:mot-de-passe)>
```

Exemple conceptuel :

```text
marie@example.com:MotDePasse123!
        ↓ encodage Base64
Authorization: Basic bWFyaWVAZXhhbXBsZS5jb206TW90RGVTYXNzZTEyMyE=
```

Base64 est un encodage, pas un chiffrement. Le header peut être décodé immédiatement.
Basic Auth doit donc être utilisé uniquement avec HTTPS en dehors d'un réseau de test isolé.

## Flux complet

```mermaid
flowchart LR
    C[Client] --> D[DelegatingFilterProxy]
    D --> F[FilterChainProxy]
    F --> B[BasicAuthenticationFilter]
    B --> AM[AuthenticationManager]
    AM --> AP[AuthenticationProvider]
    AP --> U[UserDetailsService]
    U --> DB[(PostgreSQL)]
    DB --> U
    U --> AP
    AP -->|PasswordEncoder matches| AM
    AM -->|Authenticated| SC[SecurityContext]
    SC --> AR[Authorization Rules]
    AR -->|Autorisé| EP[Contrôleur REST]
    AR -->|Refusé| E401[401 Unauthorized]
```

Le filtre lit le header `Authorization`, construit une demande `UsernamePasswordAuthenticationToken`,
la transmet à `AuthenticationManager`, puis remplit le `SecurityContext`.
L'autorisation est ensuite appliquée avant l'appel du contrôleur.

## Test avec cURL

Inscription :

```bash
curl -i -X POST http://localhost:8080/api/auth/register/conducteur \
  -H "Content-Type: application/json" \
  -d '{
    "lastName":"Durand",
    "firstName":"Marie",
    "email":"marie@example.com",
    "password":"MotDePasse123!",
    "phone":"0600000001",
    "licenseNumber":"LIC-12345"
  }'
```

Appel protégé avec identifiants valides :

```bash
curl -i -u "marie@example.com:MotDePasse123!" \
  http://localhost:8080/api/drivers
```

Appel protégé sans authentification :

```bash
curl -i http://localhost:8080/api/drivers
```

Résultats attendus :

- Identifiants valides : `200 OK`
- Sans authentification : `401 Unauthorized`
- Mauvais mot de passe : `401 Unauthorized`
- Accès public autorisé : `200/201` selon la route

# Architecture Spring Security

## Composants principaux

| Composant | Rôle |
|---|---|
| `DelegatingFilterProxy` | Pont entre le conteneur servlet et le filtre Spring Security |
| `FilterChainProxy` | Sélectionne et exécute la chaîne de filtres adaptée |
| `SecurityFilterChain` | Configure les filtres, les règles et les mécanismes d'authentification |
| `BasicAuthenticationFilter` | Lit le header Basic et déclenche l'authentification |
| `AuthenticationManager` | Coordonne la tentative d'authentification |
| `AuthenticationProvider` | Vérifie les identifiants |
| `UserDetailsService` | Charge un compte utilisateur depuis PostgreSQL |
| `UserDetails` | Représente l'utilisateur connu de Spring Security |
| `PasswordEncoder` | Encode un mot de passe et vérifie le mot de passe brut avec son hash |
| `SecurityContext` | Contient les informations d'authentification de la requête |
| `SecurityContextHolder` | Rend le contexte disponible au code applicatif |

## Pipeline de vérification

```mermaid
sequenceDiagram
    participant Client
    participant Filter as Security Filter Chain
    participant Manager as AuthenticationManager
    participant Provider as AuthenticationProvider
    participant UDS as UserDetailsService
    participant DB as PostgreSQL
    participant Encoder as BCrypt

    Client->>Filter: Authorization: Basic ...
    Filter->>Filter: Décodage Base64
    Filter->>Manager: authenticate(email, password)
    Manager->>Provider: authenticate(token)
    Provider->>UDS: loadUserByUsername(email)
    UDS->>DB: SELECT utilisateur
    DB-->>UDS: UserDetails
    UDS-->>Provider: UserDetails
    Provider->>Encoder: matches(rawPassword, hash)
    Encoder-->>Provider: true/false
    Provider-->>Manager: Authentifié ou erreur
    Manager-->>Filter: Authentication
    Filter->>Filter: SecurityContextHolder
```

## Rôle et autorité

- Une **authority** est une autorisation fine, par exemple `TRIP_CREATE`
- Un **role** est une authority conventionnellement préfixée par `ROLE_`
- Le rôle métier est stocké comme `ROLE_CONDUCTEUR` ou `ROLE_PASSAGER`
- `hasRole("CONDUCTEUR")` vérifie `ROLE_CONDUCTEUR`
- `hasAuthority("ROLE_CONDUCTEUR")` vérifie l'autorité exacte

# Fondamentaux de sécurité

## Authentification et autorisation

- **Authentification** : établir l'identité du compte
- **Autorisation** : décider si ce compte peut effectuer une action

Exemple : un passager authentifié peut créer une réservation, tandis qu'un compte conducteur
peut publier un trajet. Un utilisateur authentifié n'a pas automatiquement tous les droits.

## Menaces Web

- **Brute force** : essais répétés de mots de passe
- **XSS** : injection de code dans le navigateur
- **CSRF** : action effectuée au nom d'un utilisateur sans consentement explicite
- **Session fixation** : réutilisation forcée d'un identifiant de session
- **Vol de session** : utilisation d'une session ou d'un cookie volé

## Principes modernes

- **Defense in Depth** : combinaison de TLS, contrôles API, validation, autorisation,
  hachage des mots de passe et journalisation sûre
- **Moindre privilège** : donner uniquement les droits nécessaires
- **HTTPS obligatoire** : chiffrer les identifiants, les réponses et les données métier
- **Sécurité backend obligatoire** : les contrôles côté interface ne suffisent jamais

## Documentation théorique disponible

- [Sécurité Web](Documentation%20Spring%20Security/S%C3%A9curit%C3%A9%20Web/)
- [Authentification et autorisation](Documentation%20Spring%20Security/S%C3%A9curit%C3%A9%20Web/authentication-vs-authorization.md)
- [HTTPS](Documentation%20Spring%20Security/S%C3%A9curit%C3%A9%20Web/The%20Importance%20of%20HTTPS.md)
- [Attaques Web](Documentation%20Spring%20Security/S%C3%A9curit%C3%A9%20Web/web-attacks.md)
- [Defense in Depth et moindre privilège](Documentation%20Spring%20Security/S%C3%A9curit%C3%A9%20Web/Security%20Principles:%20Defense%20in%20Depth%20&%20Least%20Privilege.md)
- [Sécurité backend des API REST](Documentation%20Spring%20Security/S%C3%A9curit%C3%A9%20Web/Backend%20Security%20REST%20APIs.md)

# CSRF, CORS, sessions et Form Login

## CSRF

Pour une API REST Stateless utilisant Basic Auth, la désactivation du CSRF est adaptée :
aucun cookie de session n'est utilisé pour authentifier automatiquement chaque requête.

Pour une application navigateur utilisant des cookies et des sessions, Spring Security
attend normalement un jeton CSRF valide.

## CORS

CORS est appliqué sur les origines autorisées à appeler l'API depuis le navigateur.
Une configuration doit définir explicitement les origines, méthodes et headers autorisés.
Les requêtes pré-volées utilisent `OPTIONS` pour vérifier les méthodes et headers.
CORS ne remplace pas l'authentification ni l'autorisation.

## Sessions

Une application stateful peut utiliser `JSESSIONID` stocké dans un cookie.
Elle doit appliquer une protection contre la fixation de session lors de l'authentification,
sécuriser la configuration des cookies, gérer `remember-me` avec prudence et invalider
la session au logout.

## Form Login

`formLogin()` utilise `UsernamePasswordAuthenticationFilter`. Après authentification,
Spring Security stocke généralement `Authentication` dans une session et renvoie le client
vers une page de succès ou d'échec.

```mermaid
flowchart LR
    F[Formulaire login] --> UF[UsernamePasswordAuthenticationFilter]
    UF --> AM[AuthenticationManager]
    AM --> AP[AuthenticationProvider]
    AP --> UDS[UserDetailsService]
    UDS --> DB[(PostgreSQL)]
    DB --> UDS
    UDS --> AP
    AP --> AM
    AM --> S[(Session JSESSIONID)]
    S -->|Succès| SR[Redirection success]
    S -->|Échec| FR[Redirection failure]
```

Form Login est donc **stateful**, tandis que Basic Auth est **stateless** :

| Critère | Form Login | Basic Auth |
|---|---|---|
| État | Session côté serveur | Aucun état de session |
| Identifiant navigateur | Cookie JSESSIONID | Header envoyé à chaque requête |
| Protection CSRF | En général nécessaire | Désactivée dans ce POC REST |
| Cas d'usage | Application Web avec session | POC/API machine-à-machine |

# Scénarios de test

| # | Scénario | Résultat attendu |
|---|---|---|
| 1 | Inscription valide d'un conducteur | `201`, mot de passe absent de la réponse |
| 2 | Inscription valide d'un passager | `201`, mot de passe absent de la réponse |
| 3 | Inscription avec un email déjà utilisé | `409 Conflict` |
| 4 | Champs obligatoires manquants | `400 Bad Request` |
| 5 | Mot de passe enregistré en base | Hash commençant par `$2a$`, `$2b$` ou `$2y$` |
| 6 | Endpoint protégé avec identifiants valides | `200 OK` |
| 7 | Endpoint protégé sans authentification | `401 Unauthorized` |
| 8 | Endpoint protégé avec mauvais mot de passe | `401 Unauthorized` |

## Test unitaire attendu

Le service d'inscription devra être testé avec JUnit 5 et Mockito :

- Email déjà utilisé
- Mot de passe haché avant sauvegarde
- Rôle conducteur attribué automatiquement
- Rôle passager attribué automatiquement
- Mot de passe absent de l'objet renvoyé
- Erreur métier traduite en réponse HTTP appropriée

# Vue d'ensemble des endpoints métier

## Conducteurs

- `GET /api/drivers/{id}`
- `GET /api/drivers`
- `GET /api/drivers/search?keyword={mot}`
- `PUT /api/drivers/{id}`
- `DELETE /api/drivers/{id}`

## Passagers

- `GET /api/passengers/{id}`
- `GET /api/passengers`
- `GET /api/passengers/search?email={email}`
- `PUT /api/passengers/{id}`
- `DELETE /api/passengers/{id}`
- `GET /api/passengers/{id}/bookings`

## Véhicules

- `POST /api/vehicles/{driverId}`
- `GET /api/vehicles/{id}`
- `GET /api/vehicles/driver/{driverId}`
- `PUT /api/vehicles/{id}`
- `DELETE /api/vehicles/{id}`

## Trajets

- `POST /api/trips?driverId={driverId}`
- `GET /api/trips/{id}`
- `GET /api/trips`
- `GET /api/trips/driver/{driverId}`
- `GET /api/trips/search`
- `PUT /api/trips/{id}?driverId={driverId}`
- `PATCH /api/trips/{id}/complete?driverId={driverId}`
- `PATCH /api/trips/{id}/cancel?driverId={driverId}`
- `GET /api/trips/{id}/remaining-seats`
- `GET /api/trips/{id}/bookings`

## Réservations

- `POST /api/bookings`
- `GET /api/bookings/{id}`
- `GET /api/bookings/passenger/{passengerId}`
- `PATCH /api/bookings/{id}/cancel?passengerId={passengerId}`
- `POST /api/bookings/calculate-price`

# Livrables de la phase

- Implémentation fonctionnelle Basic Auth
- Entité `Utilisateur` liée aux profils conducteur/passager
- Inscription conducteur et passager
- Documentation détaillée du pipeline Spring Security
- Schémas d'authentification et d'architecture
- Diagramme UML mis à jour
- Collection Postman
- Tests JUnit 5 / Mockito
- Projet Jira présenté lors de l'évaluation
- Lien GitHub vers le code complet

# Bonnes pratiques

- Ne jamais enregistrer un mot de passe en clair
- Ne jamais renvoyer le champ `password`
- Ne jamais placer des secrets dans les logs
- Hacher avec BCrypt avant la sauvegarde
- Utiliser HTTPS en production
- Valider les champs côté API
- Vérifier l'unicité métier avant ou pendant l'inscription
- Séparer les responsabilités entre contrôleur, service, repository et sécurité
- Tester les erreurs `400`, `401`, `409` et les réponses `201`

# Licence

Projet à usage pédagogique et interne, sauf spécification contraire de l'organisation propriétaire.
# Carpooling-Platform-API-Security-JWT
