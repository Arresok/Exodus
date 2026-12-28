// -----------------------------------------
// Blastproof Glass (meteorite & explosion protection)
// Raises explosionResistance to Obsidian level (1200.0) for all glass & window
// blocks/panes so meteorite blasts (Collapse & Enhanced Celestials) cannot
// shatter glass roofs/greenhouses or penetrate behind them. Mining speed unchanged.
// -----------------------------------------

BlockEvents.modification((event) => {
    event.modify(/(^|:|_)(glass|window)($|_)/, (block) => {
        block.setExplosionResistance(1200.0);
    });
});
