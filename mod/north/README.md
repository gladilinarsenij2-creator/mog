# Hit North 2.83.0

В папке launcher/src/assets/studio уже лежат собранные JAR. Для повторной сборки этого дополнения укажи JDK 25 в JAVA_HOME, открой терминал в корне source и выполни команды.

```sh
python mod/north/build.py
python mod/north/test.py
cd launcher
npm ci
npm test
npm exec -- electron-builder --win --dir --x64 --publish never
cd build
makensis -INPUTCHARSET UTF8 installer.nsi
```

Сборка дополнения использует Python 3.10+ и JDK 25. JAVA21_HOME позволяет отдельно прогнать тест 1.21.11 на Java 21. Для сборки установщика нужны Windows, Node.js 22 или 24 и NSIS 3. Для проверки интерфейса после npm ci из папки launcher запусти `npx electron test/north-ui.cjs`. Снимки тестового профиля попадут в dist/preview. Для проверки мыши, отмены, повтора и сохранения рисунка выполни `npx electron test/north-pointer.cjs`.

Скрипт build.py компилирует код дополнения и помещает его в поставляемые JAR. Исходные модули в assets/mods сохраняются. Классы из test загружаются только во временной папке теста. Они имитируют экран, рендерер и игровые события. При изменении сигнатур в MenuHooks.java сначала пересобери базовые JAR 2.82.0 или восстанови их из исходного ZIP, так как повторный запуск пропускает уже подключённые хуки.

Если нужен полный цикл сборки Aura с установленными профилями игры, скрипт mod/aura/lab.py вызывает сборку North последним шагом. В mod/aura сохранены старые Labels и ReviewFx для исходной сборки. Версии этих классов в mod/north включают изменения сезона.
