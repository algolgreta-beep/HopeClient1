package dev.wtfpolar.menu;

import java.util.List;

final class MenuChangelog {
    static final String DATE = "08.12.26";
    static final String SUMMARY = "Новый Click GUI, автобай и Baritone";
    static final List<String> DESCRIPTION = List.of("Добавили вкладку Dropdown, обновили аукцион", "и сделали повороты Baritone плавнее.");
    static final List<Section> SECTIONS = List.of(
        new Section("Click GUI", List.of(
            "Добавлена вкладка Dropdown: пять колонок категорий на размытом фоне, описание модуля сверху и поиск снизу.",
            "Вкладка переключается настройкой «Вкладка» в модуле Click Gui и подстраивается под размер окна.")),
        new Section("AutoBuy", List.of(
            "Обновлён экран AutoBuy: новые вкладки, поиск, карточка предмета с превью и тумблер включения.",
            "Убраны кнопки «Покупать», «Фильтры предмета» и «Парсить выбранные». Предметы добавляются ПКМ и убираются ЛКМ по сетке.",
            "История покупок в аукционе теперь размытая карточка: цена, цена за штуку, время покупки и продавец в подсказке.")),
        new Section("Auto Paster", List.of(
            "Новый модуль: парсит цены на аукционе со случайными интервалами 3–5 секунд и паузами.",
            "Отдельные режимы для FT и SP.")),
        new Section("Auction Helper", List.of(
            "Перед продажей модуль смотрит цены 3–5 секунд, а выставляет лот через 3–4 секунды.",
            "Паузы между страницами и все задержки настраиваются, рандомизацию можно выключить.")),
        new Section("Baritone", List.of(
            "Повороты камеры идут плавными дугами и S-кривыми.",
            "Поворот распределяется по кадрам, без рывков 20 раз в секунду.")),
        new Section("Модули", List.of(
            "Улучшена производительность: встроен Sodium, облегчена отрисовка HUD."))
    );

    private MenuChangelog() { }
    record Section(String title, List<String> items) { }
}
