/** Un libro de Excel mínimo: texto, fechas e importes en euros. Un .xlsx es un ZIP con XML dentro. */
export type Cell = string | { day: string } | { cents: number } | null;
export interface Sheet { name: string; head: string[]; widths: number[]; rows: Cell[][] }

const table = Uint32Array.from({ length: 256 }, (_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1; return n >>> 0; });
const crc = (b: Uint8Array) => { let c = ~0; for (const x of b) c = table[(c ^ x) & 255]! ^ (c >>> 8); return ~c >>> 0; };
/** Sin comprimir: son pocos datos y así no hace falta ninguna librería. */
export function zip(files: [string, string][]): Uint8Array {
  const enc = new TextEncoder(), parts: Uint8Array[] = [], index: Uint8Array[] = [];
  let at = 0;
  const pack = (sig: number, fields: [size: 2 | 4, value: number][], ...rest: Uint8Array[]) => {
    const head = new DataView(new ArrayBuffer(4 + fields.reduce((n, [s]) => n + s, 0)));
    head.setUint32(0, sig, true);
    let p = 4;
    for (const [s, v] of fields) { if (s === 2) head.setUint16(p, v, true); else head.setUint32(p, v, true); p += s; }
    return [new Uint8Array(head.buffer), ...rest];
  };
  const size = (list: Uint8Array[]) => list.reduce((n, x) => n + x.length, 0);
  for (const [name, text] of files) {
    const n = enc.encode(name), data = enc.encode(text);
    // versión 2.0, nombres en UTF-8, sin comprimir, 1 de enero de 1980
    const common: [2 | 4, number][] = [[2, 20], [2, 0x800], [2, 0], [2, 0], [2, 0x21], [4, crc(data)], [4, data.length], [4, data.length], [2, n.length], [2, 0]];
    index.push(...pack(0x02014b50, [[2, 20], ...common, [2, 0], [2, 0], [2, 0], [4, 0], [4, at]], n));
    const local = pack(0x04034b50, common, n, data);
    parts.push(...local);
    at += size(local);
  }
  const all = [...parts, ...index, ...pack(0x06054b50, [[2, 0], [2, 0], [2, files.length], [2, files.length], [4, size(index)], [4, at], [2, 0]])], out = new Uint8Array(size(all));
  let p = 0;
  for (const x of all) { out.set(x, p); p += x.length; }
  return out;
}

// fuera lo que XML no admite, o Excel daría el archivo por dañado
const esc = (s: string) => s.toWellFormed().replace(/[\u0000-\u0008\u000b\u000c\u000e-\u001f\ufffe\uffff]/g, "").replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
const col = (i: number) => String.fromCharCode(65 + i);
const text = (ref: string, s: string, style: number) => `<c r="${ref}" s="${style}" t="inlineStr"><is><t xml:space="preserve">${esc(s)}</t></is></c>`;
/** Excel cuenta los días desde el 30 de diciembre de 1899. */
export const serial = (day: string) => (Date.parse(day) - Date.parse("1899-12-30")) / 864e5;
const cell = (ref: string, c: Cell) => (c === null || c === "" ? "" : typeof c === "string" ? text(ref, c, 0) : "day" in c ? `<c r="${ref}" s="2"><v>${serial(c.day)}</v></c>` : `<c r="${ref}" s="3"><v>${c.cents / 100}</v></c>`);
const XML = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>\n', MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main", REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships", PKG = "http://schemas.openxmlformats.org/package/2006", TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml";
const sheetXml = ({ head, widths, rows }: Sheet) => `${XML}<worksheet xmlns="${MAIN}"><sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>`
  + `<cols>${widths.map((w, i) => `<col min="${i + 1}" max="${i + 1}" width="${w}" customWidth="1"/>`).join("")}</cols>`
  + `<sheetData><row r="1">${head.map((h, i) => text(`${col(i)}1`, h, 1)).join("")}</row>${rows.map((r, y) => `<row r="${y + 2}">${r.map((c, i) => cell(`${col(i)}${y + 2}`, c)).join("")}</row>`).join("")}</sheetData>`
  + `<autoFilter ref="A1:${col(head.length - 1)}${rows.length + 1}"/></worksheet>`;
const STYLES = `${XML}<styleSheet xmlns="${MAIN}"><numFmts count="1"><numFmt numFmtId="164" formatCode="#,##0.00\\ &quot;€&quot;"/></numFmts><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>`
  + '<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>'
  + `<cellXfs count="4">${[[0, 0], [0, 1], [14, 0], [164, 0]].map(([n, f]) => `<xf numFmtId="${n}" fontId="${f}" fillId="0" borderId="0" xfId="0" applyNumberFormat="1" applyFont="1"/>`).join("")}</cellXfs></styleSheet>`;

export const TYPE_XLSX = `${TYPE}.sheet`;
export const workbook = (sheets: Sheet[]): Uint8Array => zip([
  ["[Content_Types].xml", `${XML}<Types xmlns="${PKG}/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="${TYPE}.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="${TYPE}.styles+xml"/>${sheets.map((_, i) => `<Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="${TYPE}.worksheet+xml"/>`).join("")}</Types>`],
  ["_rels/.rels", `${XML}<Relationships xmlns="${PKG}/relationships"><Relationship Id="rId1" Type="${REL}/officeDocument" Target="xl/workbook.xml"/></Relationships>`],
  ["xl/workbook.xml", `${XML}<workbook xmlns="${MAIN}" xmlns:r="${REL}"><sheets>${sheets.map((s, i) => `<sheet name="${esc(s.name)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>`).join("")}</sheets></workbook>`],
  ["xl/_rels/workbook.xml.rels", `${XML}<Relationships xmlns="${PKG}/relationships">${sheets.map((_, i) => `<Relationship Id="rId${i + 1}" Type="${REL}/worksheet" Target="worksheets/sheet${i + 1}.xml"/>`).join("")}<Relationship Id="rId${sheets.length + 1}" Type="${REL}/styles" Target="styles.xml"/></Relationships>`],
  ["xl/styles.xml", STYLES],
  ...sheets.map((s, i): [string, string] => [`xl/worksheets/sheet${i + 1}.xml`, sheetXml(s)]),
]);
