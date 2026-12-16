extends RefCounted
# Class scores: the average method complexity, plus one when there are several methods.

const LIMIT := 3


func top_level(a, b):
	if a:
		return b
	return a


class Empty:
	pass


class OnlyData:
	var x := 0
	var y := 0
	const ORIGIN := Vector2.ZERO
	signal moved


class SingleMethod:
	func only(value):
		if value:
			return 1
		elif value == null:
			return 2
		return 3


class Inventory extends RefCounted:
	var items := {}

	func _init(initial := {}):
		items = initial

	func add(name: String, count := 1) -> void:
		if count <= 0:
			return
		if items.has(name):
			items[name] += count
		else:
			items[name] = count

	func remove(name: String, count := 1) -> bool:
		if not items.has(name):
			return false
		if items[name] < count:
			return false
		items[name] -= count
		if items[name] == 0:
			items.erase(name)
		return true

	static func merge(a: Inventory, b: Inventory) -> Inventory:
		var merged := Inventory.new()
		for source in [a, b]:
			for name in source.items:
				merged.add(name, source.items[name])
		return merged


class Outer:
	var depth := 0

	func outer_method():
		if depth > 0:
			return depth
		return 0

	class Nested:
		func nested_method(values):
			for value in values:
				if value:
					return value
			return null

		class DeeplyNested:
			func deep():
				while true:
					break

	func after_nested():
		for i in LIMIT:
			for j in LIMIT:
				if i == j:
					continue


func after_classes(value):
	match value:
		1:
			return "one"
		_:
			return "many"


class Compact: var value := 0


class CompactWithMethod: func get_it(): return 1
