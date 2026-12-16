extends Node
# Statements that share a line with their header.

func empty(): pass

func one_liner(a): return a * 2

func inline_if(a): if a: return 1

func inline_if_else(a):
	if a: return 1
	elif a == null: return 2
	else: return 3

func inline_loops(values):
	for value in values: print(value)
	while values.size() > 3: values.pop_back()

func inline_nested(values, flag):
	if flag: for value in values: if value: print(value)
	for value in values: while flag: flag = false

func semicolons(a, b):
	var x = a; var y = b; x += y
	if x: pass; pass; return y
	return x;

func typed_loops(values: Array[int]) -> int:
	var total := 0
	for value: int in values:
		total += value
	for index: int in range(values.size()): total += index
	for pair: Array[int] in [[1, 2], [3, 4]]:
		total += pair[0]
	return total

func compact_block_headers(a,b):
	if(a):
		return 1
	elif(b):
		return 2
	while(a):break
	for i in(b):continue
	match(a):
		1:pass
	return 0

static func static_one_liner() -> int: return 42
