from pathlib import Path
import json

root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/darkiridium/lang'
values={
 'feature.hud.name': ('HUD','HUD'),
 'feature.hud.description': ('Game information, players nearby and Windows music','Игровая информация, игроки рядом и музыка Windows'),
 'feature.settings': ('Settings: %s','Настройки: %s'),
 'feature.options': ('Feature settings','Настройки функции'),
 'feature.no_settings': ('This feature has no settings','У этой функции нет настроек'),
 'feature.invalid_value': ('Enter a valid value','Введите допустимое значение'),
 'bind.capture': ('Press a key · Esc cancels','Нажмите клавишу · Esc отменяет'),
 'bind.tooltip': ('BIND: assign a key · Right click clears · Esc cancels','BIND: назначить клавишу · ПКМ снимает · Esc отменяет'),
 'bind.cancelled': ('Key assignment cancelled','Назначение отменено'),
 'bind.saved': ('Keybind saved','Бинд сохранён'),
 'bind.cleared': ('Keybind cleared','Бинд снят'),
 'hud.watermark': ('Watermark','Ватермарка'),
 'hud.potions': ('Potions','Эффекты'),
 'hud.near': ('Better Near · 50 m','Better Near · 50 м'),
 'hud.keybinds': ('Keybinds','Бинды'),
 'hud.cooldowns': ('Cooldowns','Кулдауны'),
 'hud.notifications': ('Notifications','Уведомления'),
 'hud.target': ('TargetHUD','TargetHUD'),
 'hud.armor': ('Armor','Броня'),
 'hud.music': ('Music · Windows','Музыка · Windows'),
 'hud.inventory': ('Inventory','Инвентарь'),
 'hud.scale': ('HUD scale','Масштаб HUD'),
 'hud.opacity': ('Panel opacity','Непрозрачность панелей'),
 'hud.editor': ('Move HUD elements','Переместить элементы HUD'),
 'hud.reset': ('Reset HUD positions','Сбросить позиции HUD'),
 'hud.editor.help': ('Drag panels · Esc saves and returns','Перетаскивайте панели · Esc сохраняет и возвращает'),
 'hud.enabled': ('Enabled %s','Включена функция %s'),
 'hud.disabled': ('Disabled %s','Выключена функция %s'),
 'hud.empty.potions': ('No active effects','Нет активных эффектов'),
 'hud.empty.near': ('No players within 50 m','В радиусе 50 м никого нет'),
 'hud.empty.keybinds': ('No active keybinds','Нет активных биндов'),
 'hud.empty.cooldowns': ('No active cooldowns','Нет активных кулдаунов'),
 'hud.empty.music': ('No active music','Нет активной музыки'),
}
for i,language in enumerate(['en_us','ru_ru']):
    path=root/(language+'.json')
    data=json.loads(path.read_text(encoding='utf-8'))
    data.update({'darkiridium.'+key:value[i] for key,value in values.items()})
    path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
