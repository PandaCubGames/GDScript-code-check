class_name Player
extends CharacterBody2D
## A typical gameplay script: the everyday mix of branches and loops.

signal died
signal health_changed(old_value: int, new_value: int)

enum State { IDLE, RUNNING, JUMPING, FALLING, DEAD }

const SPEED := 220.0
const JUMP_VELOCITY := -380.0

@export var max_health: int = 5
@export_range(0.0, 1.0) var friction := 0.2

@onready var sprite: AnimatedSprite2D = $AnimatedSprite2D
@onready var coyote_timer: Timer = %CoyoteTimer

var state: State = State.IDLE
var health := max_health
var inventory: Array[String] = []


func _ready() -> void:
	health = max_health
	sprite.play("idle")


func _physics_process(delta: float) -> void:
	if state == State.DEAD:
		return

	if not is_on_floor():
		velocity += get_gravity() * delta

	var direction := Input.get_axis("move_left", "move_right")
	if direction != 0.0:
		velocity.x = direction * SPEED
		sprite.flip_h = direction < 0.0
	else:
		velocity.x = move_toward(velocity.x, 0.0, SPEED * friction)

	if Input.is_action_just_pressed("jump") and (is_on_floor() or not coyote_timer.is_stopped()):
		velocity.y = JUMP_VELOCITY

	move_and_slide()
	_update_state()


func _update_state() -> void:
	var previous := state
	if not is_on_floor():
		state = State.JUMPING if velocity.y < 0.0 else State.FALLING
	elif absf(velocity.x) > 1.0:
		state = State.RUNNING
	else:
		state = State.IDLE

	if state != previous:
		match state:
			State.IDLE:
				sprite.play("idle")
			State.RUNNING:
				sprite.play("run")
			State.JUMPING, State.FALLING:
				sprite.play("jump")
			_:
				pass


func take_damage(amount: int) -> void:
	if amount <= 0 or state == State.DEAD:
		return
	var old := health
	health = maxi(health - amount, 0)
	health_changed.emit(old, health)
	if health == 0:
		state = State.DEAD
		died.emit()


func count_items(kind: String) -> int:
	var total := 0
	for item in inventory:
		if item == kind:
			total += 1
	return total


func drain_inventory() -> Array[String]:
	var drained: Array[String] = []
	while not inventory.is_empty():
		var item: String = inventory.pop_back()
		if item.begins_with("quest_"):
			continue
		drained.append(item)
	return drained


func describe() -> String:
	# Ternaries and boolean operators are expressions: gdradon does not count them.
	var mood := "fine" if health > 2 else "hurt" if health > 0 else "gone"
	return "%s (%d/%d)" % [mood, health, max_health]


static func clamp_health(value: int, limit: int) -> int:
	if value < 0:
		return 0
	elif value > limit:
		return limit
	return value
