// Generated from schema.json by the Tri Gradle plugin.
// Do not edit by hand.

export interface TriRuntime {
  invoke<T = unknown>(method: string, args?: unknown[]): Promise<T>;
}

export const PLUGIN_ID = "fs" as const;

export interface FsEntry {
  path: string;
  name: string;
  directory: boolean;
  size: number;
  mimeType: string | null;
  lastModified: number | null;
  createdAt: number | null;
}

export type FsFilePickerMode = "SINGLE" | "MULTIPLE";

export type FsFileType = "FILE" | "IMAGE" | "VIDEO" | "IMAGE_AND_VIDEO";

export interface FsPickedFile {
  root: string;
  path: string;
  name: string;
}

export interface FsRootInfo {
  id: string;
  name: string;
  path: string;
  kind: string;
}

export interface FsApi {
  atomicMove(source: string, destination: string, overwrite?: boolean | null, sourceRoot?: string | null, destinationRoot?: string | null): Promise<void>;
  copyRecursively(source: string, destination: string, overwrite?: boolean | null, sourceRoot?: string | null, destinationRoot?: string | null): Promise<void>;
  copyTo(source: string, destination: string, overwrite?: boolean | null, sourceRoot?: string | null, destinationRoot?: string | null): Promise<void>;
  createDirectories(path: string, mustCreate?: boolean | null, root?: string | null): Promise<void>;
  createFile(path: string, overwrite?: boolean | null, root?: string | null): Promise<void>;
  createdAt(path: string, root?: string | null): Promise<number | null>;
  delete(path: string, mustExist?: boolean | null, recursively?: boolean | null, root?: string | null): Promise<boolean>;
  exists(path: string, root?: string | null): Promise<boolean>;
  info(path: string, root?: string | null): Promise<FsEntry>;
  isDirectory(path: string, root?: string | null): Promise<boolean>;
  isRegularFile(path: string, root?: string | null): Promise<boolean>;
  lastModified(path: string, root?: string | null): Promise<number | null>;
  list(path: string, root?: string | null): Promise<FsEntry[]>;
  mimeType(path: string, root?: string | null): Promise<string | null>;
  name(path: string, root?: string | null): Promise<string>;
  openDirectoryPicker(initialPath?: string | null, initialRoot?: string | null, title?: string | null): Promise<FsRootInfo | null>;
  openFilePicker(type?: FsFileType | null, extensions?: string[] | null, mode?: FsFilePickerMode | null, maxItems?: number | null, initialPath?: string | null, initialRoot?: string | null, title?: string | null): Promise<FsPickedFile[]>;
  openFileSaver(suggestedName: string, defaultExtension?: string | null, allowedExtensions?: string[] | null, initialPath?: string | null, initialRoot?: string | null, title?: string | null): Promise<FsPickedFile | null>;
  readBytes(path: string, root?: string | null): Promise<number[]>;
  readString(path: string, root?: string | null): Promise<string>;
  releaseRoot(root: string): Promise<boolean>;
  roots(): Promise<FsRootInfo[]>;
  size(path: string, root?: string | null): Promise<number>;
  sizeRecursively(path: string, root?: string | null): Promise<number>;
  truncate(path: string, length: number, root?: string | null): Promise<void>;
  walk(path: string, maxDepth?: number | null, root?: string | null): Promise<FsEntry[]>;
  writeBytes(path: string, bytes: number[], append?: boolean | null, create?: boolean | null, root?: string | null): Promise<void>;
  writeString(path: string, string: string, append?: boolean | null, create?: boolean | null, root?: string | null): Promise<void>;
}

function runtime(): TriRuntime {
  const value = (globalThis as { tri?: TriRuntime }).tri;
  if (!value) throw new Error("tri: native runtime is not attached");
  return value;
}

export function atomicMove(source: string, destination: string, overwrite?: boolean | null, sourceRoot?: string | null, destinationRoot?: string | null): Promise<void> {
  return runtime().invoke<void>("plugin.fs.atomicMove", [source, destination, overwrite, sourceRoot, destinationRoot]);
}

export function copyRecursively(source: string, destination: string, overwrite?: boolean | null, sourceRoot?: string | null, destinationRoot?: string | null): Promise<void> {
  return runtime().invoke<void>("plugin.fs.copyRecursively", [source, destination, overwrite, sourceRoot, destinationRoot]);
}

export function copyTo(source: string, destination: string, overwrite?: boolean | null, sourceRoot?: string | null, destinationRoot?: string | null): Promise<void> {
  return runtime().invoke<void>("plugin.fs.copyTo", [source, destination, overwrite, sourceRoot, destinationRoot]);
}

export function createDirectories(path: string, mustCreate?: boolean | null, root?: string | null): Promise<void> {
  return runtime().invoke<void>("plugin.fs.createDirectories", [path, mustCreate, root]);
}

export function createFile(path: string, overwrite?: boolean | null, root?: string | null): Promise<void> {
  return runtime().invoke<void>("plugin.fs.createFile", [path, overwrite, root]);
}

export function createdAt(path: string, root?: string | null): Promise<number | null> {
  return runtime().invoke<number | null>("plugin.fs.createdAt", [path, root]);
}

export function __tri_delete(path: string, mustExist?: boolean | null, recursively?: boolean | null, root?: string | null): Promise<boolean> {
  return runtime().invoke<boolean>("plugin.fs.delete", [path, mustExist, recursively, root]);
}
export { __tri_delete as delete };

export function exists(path: string, root?: string | null): Promise<boolean> {
  return runtime().invoke<boolean>("plugin.fs.exists", [path, root]);
}

export function info(path: string, root?: string | null): Promise<FsEntry> {
  return runtime().invoke<FsEntry>("plugin.fs.info", [path, root]);
}

export function isDirectory(path: string, root?: string | null): Promise<boolean> {
  return runtime().invoke<boolean>("plugin.fs.isDirectory", [path, root]);
}

export function isRegularFile(path: string, root?: string | null): Promise<boolean> {
  return runtime().invoke<boolean>("plugin.fs.isRegularFile", [path, root]);
}

export function lastModified(path: string, root?: string | null): Promise<number | null> {
  return runtime().invoke<number | null>("plugin.fs.lastModified", [path, root]);
}

export function list(path: string, root?: string | null): Promise<FsEntry[]> {
  return runtime().invoke<FsEntry[]>("plugin.fs.list", [path, root]);
}

export function mimeType(path: string, root?: string | null): Promise<string | null> {
  return runtime().invoke<string | null>("plugin.fs.mimeType", [path, root]);
}

export function name(path: string, root?: string | null): Promise<string> {
  return runtime().invoke<string>("plugin.fs.name", [path, root]);
}

export function openDirectoryPicker(initialPath?: string | null, initialRoot?: string | null, title?: string | null): Promise<FsRootInfo | null> {
  return runtime().invoke<FsRootInfo | null>("plugin.fs.openDirectoryPicker", [initialPath, initialRoot, title]);
}

export function openFilePicker(type?: FsFileType | null, extensions?: string[] | null, mode?: FsFilePickerMode | null, maxItems?: number | null, initialPath?: string | null, initialRoot?: string | null, title?: string | null): Promise<FsPickedFile[]> {
  return runtime().invoke<FsPickedFile[]>("plugin.fs.openFilePicker", [type, extensions, mode, maxItems, initialPath, initialRoot, title]);
}

export function openFileSaver(suggestedName: string, defaultExtension?: string | null, allowedExtensions?: string[] | null, initialPath?: string | null, initialRoot?: string | null, title?: string | null): Promise<FsPickedFile | null> {
  return runtime().invoke<FsPickedFile | null>("plugin.fs.openFileSaver", [suggestedName, defaultExtension, allowedExtensions, initialPath, initialRoot, title]);
}

export function readBytes(path: string, root?: string | null): Promise<number[]> {
  return runtime().invoke<number[]>("plugin.fs.readBytes", [path, root]);
}

export function readString(path: string, root?: string | null): Promise<string> {
  return runtime().invoke<string>("plugin.fs.readString", [path, root]);
}

export function releaseRoot(root: string): Promise<boolean> {
  return runtime().invoke<boolean>("plugin.fs.releaseRoot", [root]);
}

export function roots(): Promise<FsRootInfo[]> {
  return runtime().invoke<FsRootInfo[]>("plugin.fs.roots");
}

export function size(path: string, root?: string | null): Promise<number> {
  return runtime().invoke<number>("plugin.fs.size", [path, root]);
}

export function sizeRecursively(path: string, root?: string | null): Promise<number> {
  return runtime().invoke<number>("plugin.fs.sizeRecursively", [path, root]);
}

export function truncate(path: string, length: number, root?: string | null): Promise<void> {
  return runtime().invoke<void>("plugin.fs.truncate", [path, length, root]);
}

export function walk(path: string, maxDepth?: number | null, root?: string | null): Promise<FsEntry[]> {
  return runtime().invoke<FsEntry[]>("plugin.fs.walk", [path, maxDepth, root]);
}

export function writeBytes(path: string, bytes: number[], append?: boolean | null, create?: boolean | null, root?: string | null): Promise<void> {
  return runtime().invoke<void>("plugin.fs.writeBytes", [path, bytes, append, create, root]);
}

export function writeString(path: string, string: string, append?: boolean | null, create?: boolean | null, root?: string | null): Promise<void> {
  return runtime().invoke<void>("plugin.fs.writeString", [path, string, append, create, root]);
}

