extends Node
# Indented with spaces instead of tabs.

func with_spaces(values):
    var total = 0
    for value in values:
        if value > 0:
            total += value
        elif value < 0:
            total -= value
        else:
            continue
    return total


class Spaced:
    var data = []

    func size():
        return data.size()

    func first():
        if data.is_empty():
            return null
        return data[0]
