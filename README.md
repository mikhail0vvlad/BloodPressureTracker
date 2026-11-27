# Дневник давления

Два Android-приложения используют одну базу: «Давление» для записи замеров и «Давление — отчёты» для просмотра, правок и выгрузки дневника.

## Настройка Firebase

1. Создайте проект на тарифе Spark в [консоли Firebase](https://console.firebase.google.com/).
2. Откройте **Authentication → Sign-in method** и включите **Email/Password**.
3. В **Authentication → Users** добавьте одного семейного пользователя. Сохраните его почту и пароль для входа на обоих телефонах и скопируйте UID.
4. В **Firestore Database** создайте базу **Standard edition** с идентификатором `(default)` в регионе `eur3` (Europe), в режиме Production.
5. На вкладке **Rules** вставьте [правила](firebase/firestore.rules), замените `FAMILY_UID` на UID созданного пользователя и нажмите **Publish**.
6. В настройках того же проекта зарегистрируйте два приложения Android. Для каждого скачайте его `google-services.json` и положите в нужный модуль.

   | Имя пакета | Путь от корня проекта |
   | --- | --- |
   | `app.bpdiary.mom` | `app-mom/google-services.json` |
   | `app.bpdiary.son` | `app-son/google-services.json` |

7. Пересоберите APK. При наличии файла конфигурации его модуль автоматически применит плагин Google Services. Оба APK можно собрать и без конфигурации, для входа и синхронизации она нужна.

[Инструкция Firebase для Android](https://firebase.google.com/docs/android/setup)
