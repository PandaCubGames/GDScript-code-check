extends Node
# gdradon scores `match` as an `if` plus one `elif` per branch, the wildcard included.


func single_branch(value):
	match value:
		_:
			return 0


func literals(value) -> String:
	match value:
		0:
			return "zero"
		1, 2, 3:
			return "few"
		"text":
			return "string"
		&"name":
			return "string name"
		-1:
			return "negative"
		_:
			return "other"


func guards(point: Vector2) -> String:
	match point:
		Vector2.ZERO:
			return "origin"
		var p when p.x == 0.0:
			return "on y axis"
		var p when p.y == 0.0 and p.x > 0.0:
			return "on positive x axis"
		var p when p.x == p.y or p.x == -p.y:
			return "diagonal"
		_:
			return "somewhere"


func structured(value) -> String:
	match value:
		[]:
			return "empty array"
		[1, 2, 3]:
			return "exact array"
		[var first, ..]:
			return "array starting with %s" % first
		{"type": "player", "name": var player_name}:
			return "player %s" % player_name
		{"type": "enemy", ..}:
			return "enemy"
		{}:
			return "empty dictionary"
	return "unknown"


func nested(kind: int, value) -> int:
	var result := 0
	match kind:
		TYPE_INT:
			match value:
				0:
					result = 1
				1:
					result = 2
		TYPE_ARRAY:
			for element in value:
				match element:
					null:
						continue
					_:
						result += 1
		_:
			if value:
				result = -1
	return result


func one_line_branches(key: int) -> Vector2:
	match key:
		KEY_LEFT: return Vector2.LEFT
		KEY_RIGHT: return Vector2.RIGHT
		KEY_UP: return Vector2.UP
		KEY_DOWN: return Vector2.DOWN
		_: return Vector2.ZERO


func parenthesised_subject(a, b):
	match (a + b):
		2: pass
	match [a, b]:
		[0, 0]: pass
		[_, 0]: pass
	match {"a": a}:
		{"a": 1}: pass
