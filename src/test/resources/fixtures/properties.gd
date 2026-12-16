extends Resource
# Property getters and setters are not scored by gdradon.

signal changed_value

var _volume := 0.5

var volume: float:
	get:
		if _volume < 0.0:
			return 0.0
		return _volume
	set(value):
		if value == _volume:
			return
		for listener in [1, 2, 3]:
			print(listener)
		_volume = clampf(value, 0.0, 1.0)
		changed_value.emit()

var label := "untitled":
	set(value):
		label = value if value != "" else "untitled"

var muted: bool = false:
	get = is_muted, set = set_muted

var size: Vector2i: set = _set_size

@export var tags: Array[String] = []:
	set(value):
		tags = value
		while tags.size() > 8:
			tags.pop_back()


func is_muted() -> bool:
	return muted or _volume <= 0.0


func set_muted(value: bool) -> void:
	if value != muted:
		muted = value
		changed_value.emit()


func _set_size(value: Vector2i) -> void:
	size = value


class Channel:
	var gain := 1.0:
		get:
			if gain > 2.0:
				return 2.0
			return gain

	func apply(sample: float) -> float:
		if sample > 1.0:
			return 1.0
		return sample * gain
