<div align="center">

# ⚡ ZTEanaliz — RedMagic & Android Hardware Monitor & System Optimizer

[![Android](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.9+-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Root](https://img.shields.io/badge/Root-Libsu_Superuser-red?style=for-the-badge&logo=superuser&logoColor=white)](https://github.com/topjohnwu/libsu)
[![Telegram](https://img.shields.io/badge/Telegram-@winxpsp1-2CA5E0?style=for-the-badge&logo=telegram&logoColor=white)](https://t.me/winxpsp1)

**Профессиональный программный комплекс аппаратного мониторинга, контроля температур, аналитики батареи и управления охлаждением для смартфонов ZTE Nubia RedMagic и любых производительных Android-устройств с Root-доступом.**

[📞 Связаться в Telegram (@winxpsp1)](https://t.me/winxpsp1) • [✨ Возможности](#-ключевые-возможности) • [🛠 Архитектура](#-технологический-стек) • [🚀 Установка](#-сборка-и-установка)

</div>

---

## 📌 О проекте

**ZTEanaliz** разработан специально для энтузиастов, геймеров и разработчиков, которым необходим максимальный контроль над «железом» смартфона. Приложение предоставляет детальную телеметрию в реальном времени, глубокую диагностику энергопотребления, контроль троттлинга и перегрева, а также низкоуровневые root-твики, включая управление встроенным аппаратным кулером игровых смартфонов линейки **ZTE Nubia RedMagic**.

---

## 🔥 Ключевые возможности

### 🎮 Аппаратный контроль кулера RedMagic (Fan Control)
* Прямое управление встроенным вентилятором охлаждения RedMagic через Root (`sysfs`, `setprop`, `settings`).
* Режимы работы: **Выключен (0)**, **Средний (1)**, **Турбо-максимум (2 / 255 PWM)**.
* Предотвращение троттлинга процессора во время пиковых нагрузок и игр.

### ⚡ Глубокая аналитика батареи и заряда
* **Live Discharge Graph:** отслеживание реального мгновенного тока разряда и заряда в миллиамперах (mA) с графиком в реальном времени.
* **Charging Curve:** интерактивная кривая зарядки, отображение вольтажа, емкости (mAh) и температуры ячеек.
* **Health & Stats:** подсчет циклов перезарядки, оценка износа аккумулятора и детализация по потребителям энергии через `dumpsys batterystats`.

### 🧠 Монитор процессора (SoC) и GPU
* **CPU Time-In-State:** посекундный аудит времени нахождения ядер процессора на каждой частоте.
* **Кластеры ядер:** визуализация загрузки энергоэффективных (LITTLE), производительных (BIG) и супер-ядер (Prime).
* **GPU Inspector:** частоты и загрузка графического ускорителя Adreno / Mali.
* **CPU Power Profiles:** переключение профилей управления питанием через CPU Governors (**Powersave**, **Balanced**, **Performance**).

### 🌡️ Термоконтроль и защита от перегрева
* Позонный мониторинг температур: датчики CPU, батареи, GPU, радиомодулей и шасси.
* Интеллектуальный детектор троттлинга (Thermal Throttling Guard).
* Оповещения и звуковые/визуальные предупреждения при достижении критических температур.

### 🛡️ Твики суперпользователя и оптимизация (Root / libsu)
* Очистка оперативной памяти (RAM Optimizer) с мгновенным отчетом об освобожденных мегабайтах.
* **Wakelocks Inspector:** выявление скрытых фоновых процессов и служб, препятствующих переходу устройства в режим Deep Sleep.
* **Плавающий оверлей (Overlay HUD):** компактное окно поверх игр и приложений с текущим FPS, температурой и разрядом.

### 💡 Smart Advisor (Интеллектуальный советник)
* Автоматический анализ состояния системы и выдача точных рекомендаций по продлению автономности и снижению нагрева.

---

## 🛠 Технологический стек

* **Язык разработки:** [Kotlin](https://kotlinlang.org/) (Coroutines, StateFlow, Channel)
* **Пользовательский интерфейс:** [Jetpack Compose](https://developer.android.com/jetpack/compose) + **Material Design 3**
* **Root-интеграция:** [libsu](https://github.com/topjohnwu/libsu) (Core & Service by John Wu)
* **Архитектура:** Clean Architecture + MVVM (Model-View-ViewModel)
* **Графика и чарты:** кастомные Canvas-рендеры графиков разряда, датчиков-спидометров и кривых заряда
* **Фоновые службы:** Android Foreground Service с Notification Channel и плавающий WindowManager Overlay

---

## 📱 Скриншоты и экраны интерфейса

1. **Dashboard:** Главная сводка (Спидометр разряда, профиль мощности, статус кулера, быстрые действия).
2. **Thermal Screen:** Тепловая карта датчиков, предупреждения о перегреве.
3. **Battery Detail:** Подробный профиль аккумулятора, график разряда, кривая зарядки.
4. **Apps & Wakelocks:** Анализ аппетитов приложений, спящий режим и фоновые процессы.
5. **Settings & Profiles:** Тонкая настройка мониторинга и управление профилями процессора.

---

## 🚀 Сборка и установка

### Требования
* Android Studio Iguana / Jellyfish / Koala или новее
* JDK 17
* Android SDK 34 (минимальная версия: Android 8.0 Oreo / API 26)
* Для расширенных функций (управление кулером, governors, глубокие датчики) требуются **Root-права (Magisk / KernelSU / APatch)**.

### Сборка проекта

```bash
# Клонирование репозитория
git clone https://github.com/enverseydametov/ZTEanaliz.git

# Переход в директорию
cd ZTEanaliz

# Сборка Debug APK
./gradlew assembleDebug --console=plain --no-daemon
```

Готовый файл APK будет находиться по пути:
`app/build/outputs/apk/debug/app-debug.apk`

---

## 📬 Контакты и разработка под заказ

Разработчик проекта: **Enver Seydametov** ([@enverseydametov](https://github.com/enverseydametov))

Нужна разработка Android-приложений любой сложности, автоматизация, Root-модули, боты, реверс-инжиниринг или интеграции?

* 💬 **Telegram:** [@winxpsp1](https://t.me/winxpsp1)
* 🌐 **GitHub:** [enverseydametov](https://github.com/enverseydametov)

---

## 🏷️ Теги / Keywords (для поиска и индексации)

`android` `kotlin` `jetpack-compose` `material-3` `zte` `nubia` `redmagic` `fan-control` `hardware-monitor` `battery-monitor` `root` `libsu` `kernelsu` `magisk` `system-optimizer` `cpu-throttling` `thermal-control` `cpu-time-in-state` `overclock` `android-tweaks` `winxpsp1`
