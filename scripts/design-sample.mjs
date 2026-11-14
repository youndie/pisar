#!/usr/bin/env node
// B-40: the design's sample data (reference/design/project/pisar-sample.js, frozen with the project) as
// JSON for the screenshot fixtures, which draw the same meetings the references draw. The file assigns
// one object literal to window.PISAR_SAMPLE; it is evaluated in an empty context, with nothing but a
// `window` to assign to.
//
//   node scripts/design-sample.mjs > app/src/test/resources/design/pisar-sample.json
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import vm from 'node:vm';

const file = resolve(import.meta.dirname, '../reference/design/project/pisar-sample.js');
const context = vm.createContext({ window: {} });
vm.runInContext(readFileSync(file, 'utf8'), context, { filename: file, timeout: 1000 });
process.stdout.write(JSON.stringify(context.window.PISAR_SAMPLE, null, 1) + '\n');
