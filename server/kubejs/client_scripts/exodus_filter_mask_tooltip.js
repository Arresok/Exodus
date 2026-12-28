ItemEvents.modifyTooltips((event) => {
    event.add('kubejs:exodus_filter_mask', [
        Text.green(Text.translate('tooltip.kubejs.exodus_filter_mask.slot')),
        Text.gray(Text.translate('tooltip.kubejs.exodus_filter_mask.effect')),
    ]);
});
