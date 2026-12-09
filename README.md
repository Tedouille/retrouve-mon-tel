# Retrouve mon tel

Faire sonner son téléphone Android à distance, à volume maximum, même en mode silencieux.

- **Page web** (PC, tablette, iPhone…) : https://tedouille.github.io/retrouve-mon-tel/
- **App Android** : [télécharger RetrouveMonTel.apk](https://tedouille.github.io/retrouve-mon-tel/RetrouveMonTel.apk)

## Fonctionnement

1. L'app tourne en arrière-plan et donne à chaque téléphone un **code fixe de 6 caractères** (ex. `K7M-2QX`).
2. Elle écoute le relais gratuit [ntfy.sh](https://ntfy.sh) sur le sujet `rmt-<code>`.
3. Quand la page web ou une autre app envoie `ring`, le téléphone sonne sur le flux **alarme**, au volume maximal, avec vibration. Le mode silencieux et le vibreur ne le coupent pas. Si l'app a l'accès « Ne pas déranger », ce mode est aussi levé le temps de la sonnerie, puis rétabli.
4. Pour arrêter : `stop`, le bouton à l'écran, ou automatiquement au bout de 3 minutes.

Ça marche en Wi-Fi comme en 4G/5G. Il suffit d'avoir internet des deux côtés.

Équivalent en ligne de commande :
```
curl -d ring https://ntfy.sh/rmt-k7m2qx
curl -d stop https://ntfy.sh/rmt-k7m2qx
```

## Installer l'app

1. Installer l'APK : autoriser les sources inconnues, puis « Installer quand même » si Play Protect avertit.
2. Ouvrir l'app et toucher les cases « À régler une fois » : notifications, batterie non limitée, Ne pas déranger.
3. Le point vert « Prêt à sonner » indique que tout est en place.

Samsung / Xiaomi / Huawei : Paramètres > Applications > Retrouve mon tel > Batterie > « Non restreinte ». Voir aussi https://dontkillmyapp.com.

Depuis l'app, « + Ajouter un appareil » permet de faire sonner le téléphone d'un proche.

## Contenu du dépôt

| Chemin | Rôle |
|---|---|
| `index.html`, `manifest.webmanifest`, `icon.svg` | Page web servie par GitHub Pages |
| `RetrouveMonTel.apk` | App compilée et signée (v2.1) |
| `android/` | Code de l'app (Java, sans AndroidX ni Gradle) |
| `android/build.sh` | Compilation et signature de l'APK |

## Compiler l'APK

Sous Ubuntu/Debian :
```
sudo apt install aapt dalvik-exchange zipalign apksigner default-jdk curl zip
SONNERIE_KS=/chemin/release.jks SONNERIE_KS_PASS=... ./android/build.sh
```
`android.jar` (API 34) est téléchargé depuis Maven Central au premier lancement. La clé de signature n'est **pas** dans le dépôt. Sans elle, l'APK est signé avec une clé jetable et ne s'installe pas par-dessus la version publiée.

## Limites

- Toute personne qui connaît le code peut faire sonner le téléphone, et rien d'autre.
- Un téléphone éteint, sans réseau ou en mode avion ne peut pas sonner.
