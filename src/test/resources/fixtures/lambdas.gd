extends Node
# Nothing inside a lambda is counted, wherever the lambda is written.

var on_tick := func(): pass
var on_done = func(result):
	if result:
		print("ok")
	else:
		print("failed")


func _ready() -> void:
	var button := Button.new()
	button.pressed.connect(func():
		if is_inside_tree():
			for child in get_children():
				child.queue_free()
		else:
			print("gone")
	)
	if button.disabled:
		return
	add_child(button)


func lambda_assigned_to_variable(values: Array) -> Array:
	var is_big = func(value):
		if value > 10:
			return true
		elif value < -10:
			return true
		return false
	var picked := []
	for value in values:
		if is_big.call(value):
			picked.append(value)
	return picked


func lambda_as_argument(values: Array) -> Array:
	return values.filter(func(value): return value != null).map(
		func(value):
			match typeof(value):
				TYPE_INT:
					return value * 2
				TYPE_STRING:
					return value.length()
				_:
					return 0
	)


func nested_lambdas() -> Callable:
	var outer = func():
		var inner = func():
			while true:
				if randi() % 2 == 0:
					break
		for i in 3:
			inner.call()
	return outer


func lambda_at_end_of_branch(flag: bool) -> void:
	if flag:
		var callback = func():
			if flag:
				print("captured")
		callback.call()
	elif not flag:
		pass
	var named = func compare(a, b): return a < b
	print(named)


func one_line_lambdas(values: Array) -> int:
	values.sort_custom(func(a, b): return a < b)
	var total = values.reduce(func(accum, value): return accum + value, 0)
	if total > 100: return 100
	return total
