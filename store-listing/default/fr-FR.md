# French (France) — `fr-FR`

## Title
Résolution d'écran (ResCheck)

## Short description
Résolution, DPI, Hz, HDR, Camera2 et tests pour mobile, TV, XR et Wear OS.

## Full description
ResCheck – Résolution d'écran, affichage, vidéo, caméra et matériel

Besoin de vérifier la résolution exacte de votre écran, le bucket DPI, le taux de rafraîchissement, les codecs vidéo, les capacités Camera2 ou le matériel ? Développeur testant des mises en page adaptatives, designer vérifiant la densité de pixels ou passionné découvrant un smartphone, une tablette, un pliable, un Chromebook, Android TV, un casque Android XR ou une montre Wear OS : ResCheck réunit tous les diagnostics et tests d'écran dans une interface claire et rapide.

Appuyez sur n'importe quelle caractéristique pour lire une explication simple, consulter la référence d'API Android ou de dossier de ressources (ex. res/drawable-xxhdpi/ ou values-sw600dp/) et utiliser des outils en direct.

Écran, affichage et tests intégrés
• Résolution physique, utile et logique : Dimensions en pixels (px), taille en dp, plus petite largeur (swdp), diagonale physique et explication claire physique vs utile vs interface TV avec raccourci vers les paramètres d'affichage.
• Densité, convertisseur DP ↔ PX et qualificateurs : DPI logique et physique, bucket de densité (mdpi à xxxhdpi), aperçu de l'échelle de police, convertisseur interactif DP ↔ PX / SP et copie en 1 geste des qualificateurs Android (ex. sw411dp-xxhdpi).
• Rafraîchissement, HDR et tests d'écran : Fréquence active en Hz, modes pris en charge, HDR (Dolby Vision, HDR10, HDR10+, HLG), large gamme de couleurs et multi-écrans — plus Inspecteur d'encoche et grille, Test de pixels morts / uniformité OLED et Testeur de Hz (VRR) en direct.
• Moniteur de fenêtre et pliables : Suivez en temps réel la Window Size Class (Compact à Extra-Large) et la posture pliable (Flat, Book, Tabletop).

Codecs vidéo, Camera2 et diagnostic matériel
• Lecture vidéo et Widevine DRM : Décodeurs matériel vs logiciel (H.264, H.265/HEVC, VP9, AV1, Dolby Vision), résolutions et FPS max, lecture HDR 10 bits, cible d'encodage recommandée, niveau Widevine L1/L3 et HDCP.
• Capacités Camera2 (sans autorisation) : Orientation, mégapixels, taille du capteur, ouvertures (f/), focale éq. 35 mm, modes photo/vidéo et ralenti, zoom, niveau matériel (LEGACY à LEVEL_3), RAW/OIS/EIS/HDR 10 bits, objectifs multi-caméra et extensions Camera2 — sans demander l'autorisation Appareil photo.
• Points forts, mémoire, GPU, WebView et capteurs : Points forts de l'appareil, RAM système, limites de heap, taille de page mémoire (4 Ko / 16 Ko), SoC et cœurs CPU, stockage interne, GPU et taille max de texture, Vulkan et OpenGL ES, version d'Android System WebView, ABI CPU et capteurs matériels.

Conçu pour chaque écran Android
• Smartphones, pliables et tablettes : Thèmes Material 3 clair, sombre et Dynamic Color, volets redimensionnables côte à côte et mode Tabletop.
• Ordinateurs et Chromebooks : Multi-fenêtres et multi-instances, mode grille ou liste, sélection multiple, glisser-déposer et raccourcis clavier (Ctrl+F, Ctrl+C, Ctrl+P, Ctrl+N).
• Android TV : Interface à deux volets dédiée à la télécommande D-pad avec explications en direct et tests adaptés à la TV.
• Android XR : Home Space avec passage en Full Space en un geste, panneaux spatiaux courbés déplaçables, orbiters flottants et diagnostics XR en direct.
• Wear OS : Application autonome Material 3 pour montres rondes/carrées et 225 dp, couronne rotative, capteurs montre, tests OLED/VRR et envoi du rapport au smartphone en 1 geste.

Export, impression et confidentialité
• Copie et export diagnostic : Copiez une valeur ou le rapport complet, exportez en .txt, .md, .json ou Rapport de diagnostic (.md) sans données personnelles, ou imprimez / enregistrez en PDF.
• Zéro autorisation et 100 % Open Source : Entièrement hors ligne, sans publicité, sans traceurs et sans aucune autorisation demandée.

Consultez le code source sur https://github.com/harri35/res-check
