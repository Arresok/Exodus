ItemEvents.modifyTooltips((event) => {
    event.add('kubejs:portable_void_portal', [
        Text.lightPurple(Text.translate('tooltip.kubejs.portable_void_portal.use')),
        Text.gray(Text.translate('tooltip.kubejs.portable_void_portal.bind')),
        Text.aqua('После крафта открывает кнопку в левом меню инвентаря'),
    ]);
    event.add('javd:portal_block', [
        Text.red('Установка блока отключена'),
        Text.gray('Используется только для крафта Портативного портала в Пустоту'),
    ]);
});
