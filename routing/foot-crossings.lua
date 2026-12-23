-- Пеший профиль OSRM, который переходит большие дороги по переходам.
-- Всё остальное берём из стандартного foot.lua, он лежит в образе рядом.
--
-- Штраф вместо запрета: если перехода нет в OpenStreetMap, маршрут всё равно построится,
-- но в обход, пока обход не дольше штрафа. На время в пути штраф не влияет, только на выбор дороги.

local foot = require('foot')

api_version = 4 -- foot.lua ставит 2, а там не видно соседних дорог

local MAJOR = 1
local CROSSING_WAY = 2

-- Секунды пути, которые человек пройдёт лишними, чтобы не перебегать дорогу
local JAYWALK_PENALTY = 600
-- Выйти на проезжую часть и сойти с неё не у перехода: иначе маршрут обходит штраф, пройдя по ней пару метров
local CARRIAGEWAY_PENALTY = 150
-- Идти вдоль проезжей части. Там, где тротуары не нанесены на карту, другого пути нет
local CARRIAGEWAY_RATE = 0.4

local major_roads = {
  trunk = true, trunk_link = true,
  primary = true, primary_link = true,
  secondary = true, secondary_link = true,
  tertiary = true, tertiary_link = true,
}

local function setup()
  local profile = foot.setup()
  profile.properties.weight_name = 'safe_walk'
  return profile
end

local function process_node(profile, node, result)
  foot.process_node(profile, node, result)
  local crossing = node:get_value_by_key('crossing')
  if crossing == 'no' or crossing == 'unmarked' then return end
  if crossing or node:get_value_by_key('highway') == 'crossing' then
    -- Других пометок у точки в process_turn не видно, а смысл тот же: здесь ждут и переходят
    result.traffic_lights = true
  end
end

-- Тротуар отмечен не линией, а пометкой на дороге: линия идёт по дороге, а человек — по тротуару
local function has_sidewalk(way)
  for _, key in ipairs({ 'sidewalk', 'sidewalk:both', 'sidewalk:left', 'sidewalk:right' }) do
    local value = way:get_value_by_key(key)
    if value == 'yes' or value == 'both' or value == 'left' or value == 'right' then return true end
  end
  return false
end

local function process_way(profile, way, result)
  foot.process_way(profile, way, result)
  local rate = 1
  if major_roads[way:get_value_by_key('highway')] then
    result.highway_turn_classification = MAJOR
    if not has_sidewalk(way) then rate = CARRIAGEWAY_RATE end
  elseif way:get_value_by_key('footway') == 'crossing' then
    result.highway_turn_classification = CROSSING_WAY
  end
  result.forward_rate = result.forward_speed / 3.6 * rate
  result.backward_rate = result.backward_speed / 3.6 * rate
end

local function has_major(roads)
  for i = 1, #roads do
    if roads[i].highway_turn_classification == MAJOR then return true end
  end
  return false
end

local function process_turn(profile, turn)
  -- То же, что в foot.lua: он рассчитан на старую версию API
  turn.duration = turn.is_u_turn and profile.properties.u_turn_penalty or 0
  if turn.has_traffic_light then turn.duration = profile.properties.traffic_signal_penalty end
  turn.weight = turn.duration
  if turn.has_traffic_light then return end

  local source, target = turn.source_highway_turn_classification, turn.target_highway_turn_classification
  if source == MAJOR and target == MAJOR then return end
  if source == MAJOR or target == MAJOR then
    turn.weight = turn.weight + CARRIAGEWAY_PENALTY
  elseif source ~= CROSSING_WAY and target ~= CROSSING_WAY
      and has_major(turn.roads_on_the_right) and has_major(turn.roads_on_the_left) then
    turn.weight = turn.weight + JAYWALK_PENALTY
  end
end

return { setup = setup, process_node = process_node, process_way = process_way, process_turn = process_turn }
