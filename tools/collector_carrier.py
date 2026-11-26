"""Low, non-occluding client carriers for the collector's 12 existing appearances."""
import re

AUTO_STATE = 'lower_tripwire'


def patch(text):
    """Replace only collector appearance carriers; preserve comments and custom config."""
    heading = re.search(r'(?m)^blocks:\s*$', text)
    if heading is None:
        raise ValueError('Missing blocks section')
    match = re.search(r'(?m)^  genlite:resource_collector:[^\n]*\n', text[heading.end():])
    if match is None:
        raise ValueError('Missing collector block')
    start = heading.end() + match.start()
    next_block = re.search(r'(?m)^  [^ #\n][^\n]*:\s*(?:#.*)?$', text[start + len(match.group()):])
    end = start + len(match.group()) + next_block.start() if next_block else len(text)
    section = text[start:end]
    count = 0
    def replace(found):
        nonlocal count
        count += 1
        return found[1] + "          auto_state: '" + AUTO_STATE + "'"
    section = re.sub(r'(        (facing=(?:north|east|south|west),mode=[0-2]):\s*\n)'
                     r'          (?:state|auto_state): [^\n]+', replace, section)
    if count != 12:
        raise ValueError(f'Expected 12 collector appearances, found {count}')
    section = section.replace('低矮碰撞：闭合底部活板门承载状态，高度 3/16 格，不附加活板门行为。',
                              '低矮载体：地毯高度 1/16 格，无右键开合；颜色仅区分状态，外观仍使用机器模型。')
    section = section.replace('低矮载体：地毯高度 1/16 格，无右键开合；颜色仅区分状态，外观仍使用机器模型。',
                              '低矮载体：使用 lower_tripwire，不剔除下方地面；无完整方块碰撞和右键开合，外观仍使用机器模型。')
    return text[:start] + section + text[end:]
