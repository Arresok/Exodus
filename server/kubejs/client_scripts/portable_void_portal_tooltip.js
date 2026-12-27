ItemEvents.modifyTooltips((event) => {
    event.add('kubejs:portable_void_portal', [
        Text.lightPurple(Text.translate('tooltip.kubejs.portable_void_portal.use')),
        Text.gray(Text.translate('tooltip.kubejs.portable_void_portal.bind')),
    ]);
});
