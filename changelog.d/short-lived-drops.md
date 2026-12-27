bump: minor

### Added

- `ShortLivedDrops.makeShortLived(item, ticks)`: another mod can give one dropped item a short life. When the time
  is up the item is gone: no block is placed, no barrel is used, it merges with nothing and nothing extends its
  time. Every other item despawns as before.
