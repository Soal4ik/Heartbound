# Heartbound — GUI textures (character menu)

Временные заглушки. Все файлы можно заменять своими PNG с теми же именами и размерами.

## Корень
`src/main/resources/assets/heartbound/textures/gui/character/`

| Файл | Размер | Назначение |
|---|---|---|
| `frame.png` | 24×24 | Основная рамка окна, nine-slice, граница 8 px |
| `portrait_frame.png` | 72×72 | Рамка портрета, nine-slice, граница 12 px |
| `scrollbar.png` | 8×8 | Ползунок прокрутки (растягивается по высоте) |

## buttons/
Nine-slice, граница 8 px, размер 24×24.

| Файл | Назначение |
|---|---|
| `normal.png` | обычное состояние кнопки |
| `hover.png` | наведение курсора |
| `disabled.png` | недоступная кнопка |

## icons/
Все иконки 16×16, белые пиксели на прозрачном фоне (можно перекрашивать своими).

`orders.png`, `inventory.png`, `talk.png`, `interactions.png`, `romance.png`, `settings.png`, `exit.png`, `follow.png`, `stay.png`, `sit.png`, `lie.png`, `home.png`, `back.png`

## bars/
64×8, растягиваются по ширине.

| Файл | Назначение |
|---|---|
| `health_background.png` | фон полосы здоровья |
| `health_fill.png` | заполнение здоровья |
| `trust_background.png` | фон полосы доверия (зарезервировано) |
| `trust_fill.png` | заполнение доверия (зарезервировано) |

## Правила замены
- Имена и размеры менять нельзя без правки `CharacterMenuTextures`.
- Допустима прозрачность (RGBA).
- Рамки и кнопки рисуются nine-slice, поэтому растягиваются без искажения углов.
