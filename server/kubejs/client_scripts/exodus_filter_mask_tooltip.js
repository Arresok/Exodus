ItemEvents.modifyTooltips((event) => {
    event.add('kubejs:exodus_filter_mask', [
        Text.green(Text.translate('tooltip.kubejs.exodus_filter_mask.slot')),
        Text.gray(Text.translate('tooltip.kubejs.exodus_filter_mask.effect')),
        Text.aqua('Полностью отключает визуальные эффекты бурь, тумана, тряски и метеоритов'),
    ]);
});
