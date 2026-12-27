ItemEvents.modifyTooltips((event) => {
    event.add('kubejs:cs2_case', [
        Text.gold(Text.translate('tooltip.kubejs.cs2_case.use')),
        Text.green(Text.translate('tooltip.kubejs.cs2_case.dupe')),
        Text.gray(Text.translate('tooltip.kubejs.cs2_case.sources')),
    ]);
});
