@tool
@icon("res://icon.svg")
extends Node
# Text that looks like code but is not: strings, comments, node paths, continuations.

const TEMPLATE := """
func not_a_function():
	if not_a_branch:
		pass
"""

const SINGLE := '''
class NotAClass:
	func nope(): pass
'''

const QUOTES := "if a: # still a string \" for x in y:"
const APOSTROPHES := 'while "true": \' match x:'
const RAW := r"\d+: if (\w+)"
const PATH := ^"Parent/if/while"
const NAME := &"for"

# func commented_out():
#	if nothing:
#		pass

var table := {
	"if": 1,
	"for": [1, 2, 3],
	"while": {"match": null},
}

var long_condition := 1 if table.has("if") \
	else 2


func strings_and_comments(text: String) -> int:  # if this were code: for x in y:
	var count := 0  # while true:
	if text.contains("if x:"):  # one real branch
		count += 1
	if text == """
if fake:
	for also_fake in []:
		pass
""":
		count += 2
	# elif commented: pass
	return count


func continuations(a: bool, b: bool, c: bool) -> bool:
	if a and \
			b and \
			c:
		return true
	var total = 1 + \
		2 + \
		3
	return total > 5 \
		or a


func multi_line_brackets(values: Array) -> Dictionary:
	var result := {
		"first": values[0] if values.size() > 0 else null,
		"count": values.size(),
	}
	for key in [
		"first",
		"count",
	]:
		if (
			result.has(key)
			and result[key] != null
		):
			print(
				key,
				result[key],
			)
	return result


func node_paths() -> void:
	var a = $Sprite2D
	var b = $"../Enemies/Boss"
	var c = %HealthBar
	var d = $UI/Panel/Label
	if a and b:
		c.value = d.text.length()


@warning_ignore("unused_parameter")
func annotated(delta: float) -> void:
	@warning_ignore("integer_division")
	var half := 5 / 2
	if half:
		pass


@rpc("any_peer", "call_local", "reliable")
func remote_call(payload: Dictionary) -> void:
	for key in payload:
		print(key)


func default_arguments(a := {"if": 1}, b = [1, 2], c: Callable = func(): return 1, d := "x: y") -> void:
	if a:
		pass


func keywords_as_members(thing) -> void:
	thing.match = 1
	thing.for_each(func(x): return x)
	var else_value = thing.if_present
	var matcher = thing.matches("if")
	print(else_value, matcher)


func unicode_names(données: Array) -> int:
	var größe := données.size()
	if größe > 0:
		return größe
	return 0


func   oddly_spaced  (  a  )  :
	if   a  :
		return   1
	return 0


func await_and_signals() -> void:
	await get_tree().process_frame
	if await _slow():
		pass
	while not await _slow():
		break


func _slow() -> bool:
	return true
