import {
  Children, Fragment, createContext, forwardRef, isValidElement, useCallback,
  useContext, useId, useLayoutEffect, useState,
} from 'react';
import { createPortal } from 'react-dom';
import { CircleAlert, LoaderCircle, X } from 'lucide-react';
import { toast } from 'sonner';
import { Button as UIButton } from '@/components/ui/button';
import { Input as UIInput } from '@/components/ui/input';
import { Textarea as UITextarea } from '@/components/ui/textarea';
import { Badge as UIBadge } from '@/components/ui/badge';
import * as DialogPrimitive from '@radix-ui/react-dialog';
import { Dialog, DialogPortal, DialogOverlay, DialogTitle } from '@/components/ui/dialog';
import { Tabs as UITabs, TabsList, TabsTrigger, TabsContent } from '@/components/ui/tabs';
import { DropdownMenu, DropdownMenuTrigger, DropdownMenuContent, DropdownMenuItem } from '@/components/ui/dropdown-menu';
import { Popover as UIPopover, PopoverTrigger as UIPopoverTrigger, PopoverContent as UIPopoverContent } from '@/components/ui/popover';
import { Tooltip as UITooltip, TooltipTrigger, TooltipContent } from '@/components/ui/tooltip';
import { useTheme } from '@/context/theme-provider';

const dimensions = { full: '100%', auto: 'auto', xs: '20rem', sm: '24rem', md: '28rem', lg: '32rem', xl: '36rem', container: '100%' };
const spacing = new Set(['padding','paddingInline','paddingBlock','paddingTop','paddingBottom','paddingLeft','paddingRight','margin','marginInline','marginBlock','marginTop','marginBottom','marginLeft','marginRight','gap','rowGap','columnGap','top','bottom','left','right']);
const aliases = {
  p:'padding', px:'paddingInline', py:'paddingBlock', pt:'paddingTop', pb:'paddingBottom', ps:'paddingInlineStart', pe:'paddingInlineEnd', ms:'marginInlineStart', me:'marginInlineEnd', pl:'paddingLeft', pr:'paddingRight',
  m:'margin', mx:'marginInline', my:'marginBlock', mt:'marginTop', mb:'marginBottom', ml:'marginLeft', mr:'marginRight',
  w:'width', minW:'minWidth', maxW:'maxWidth', h:'height', minH:'minHeight', maxH:'maxHeight',
  bg:'background', bgColor:'backgroundColor', pos:'position', align:'alignItems', justify:'justifyContent', direction:'flexDirection', wrap:'flexWrap',
  shadow:'boxShadow', templateColumns:'gridTemplateColumns', templateRows:'gridTemplateRows',
  spacing:'gap', spacingX:'columnGap', spacingY:'rowGap', rounded:'borderRadius',
};
const cssKeys = new Set([
  ...Object.keys(aliases), ...Object.values(aliases), 'display','position','top','right','bottom','left','inset','zIndex','gap','rowGap','columnGap',
  'flex','flexDir','flexDirection','flexWrap','flexGrow','flexShrink','flexBasis','alignItems','alignSelf','justifyContent','justifyItems','justifySelf',
  'order','gridColumn','gridRow','gridTemplateColumns','gridTemplateRows','gridAutoColumns','gridAutoFlow',
  'fontSize','fontWeight','fontFamily','fontStyle','lineHeight','letterSpacing','textAlign','textTransform','textDecoration',
  'color','border','borderWidth','borderTopWidth','borderBottomWidth','borderColor','borderStyle','borderRadius','boxShadow','opacity',
  'overflow','overflowX','overflowY','overflowWrap','wordBreak','whiteSpace','cursor','objectFit','verticalAlign','aspectRatio','tableLayout','borderCollapse','borderSpacing','minWidth',
]);
const themeColors = (value, property) => {
  if (typeof value !== 'string' || !/^(?:[a-zA-Z]+\.[0-9]+|chakra-body-bg|white|black)$/.test(value)) return value;
  const family = value.split('.')[0];
  if (property === 'borderColor') return 'var(--border)';
  if (property === 'color' && value === 'white') return 'var(--foreground)';
  if (family === 'red') return property === 'color' ? 'var(--destructive)' : 'var(--bm-danger-bg)';
  if (family === 'orange' || family === 'yellow') return property === 'color' ? 'var(--bm-warning)' : 'var(--bm-warning-bg)';
  if (family === 'green') return property === 'color' ? 'var(--bm-success)' : 'var(--bm-success-bg)';
  if (family === 'blue' || family === 'brand' || family === 'teal' || family === 'purple') {
    return property === 'color' ? 'var(--bm-link)' : 'var(--bm-blue-bg)';
  }
  if (property === 'color') return /[789]00|black/.test(value) ? 'var(--foreground)' : 'var(--muted-foreground)';
  return /chakra-body-bg|white|Alpha/.test(value) ? 'var(--card)' : 'var(--muted)';
};
const fontSizes = { xs:'.75rem', sm:'.8125rem', md:'.875rem', lg:'1rem', xl:'1.125rem', '2xl':'1.35rem','3xl':'1.65rem','4xl':'2rem' };
const weights = { normal:400, medium:500, semibold:600, bold:700, extrabold:800 };
const radii = { sm:'4px', md:'8px', lg:'12px', xl:'14px', '2xl':'16px', full:'9999px' };
const propSkips = new Set(['colorScheme','variant','size','isOpen','isDisabled','isInvalid','isRequired','isLoading','isReadOnly','isChecked','isIndeterminate','isTruncated','noOfLines','scrollBehavior','isLazy','loadingText','iconSpacing','emptyColor','textStyle','focusBorderColor','errorBorderColor','tabIndexOverride','usePortal','sx','isNumeric','leftIcon','rightIcon','_hover','_active','_focus','_focusVisible','_checked','_disabled','_placeholder','_dark','__css']);
const tabsIndex = createContext(0);
const lazyTabs = createContext(false);

function cssValue(property, value) {
  if (value == null || value === false) return undefined;
  if (spacing.has(property) && (typeof value === 'number' || /^-?\d+(\.\d+)?$/.test(value))) return `${Number(value) * 4}px`;
  if (/^(min|max)?(Width|Height)$/i.test(property)) return dimensions[value] || (typeof value === 'string' && /^\d+$/.test(value) ? Number(value) * 4 : value);
  if (property === 'color' || property.startsWith('background') || property === 'borderColor') return themeColors(value, property);
  if (property === 'fontWeight') return weights[value] || value;
  if (property === 'fontSize') return fontSizes[value] || value;
  if (property === 'borderRadius') return radii[value] || value;
  if (property === 'boxShadow') return value === 'none' || value === 'unset' ? 'none' : 'var(--bm-shadow)';
  if (property === 'zIndex') return { dropdown:20, popover:70, modal:50 }[value] || value;
  return value;
}

function viewProps(props) {
  const dom = {};
  const style = {};
  const responsive = new Set();
  for (const [key, value] of Object.entries(props)) {
    if (key === 'style' || key === 'className' || key === 'as' || key === 'children') continue;
    if (cssKeys.has(key)) {
      const property = aliases[key] || (key === 'flexDir' ? 'flexDirection' : key);
      if (value && typeof value === 'object') {
        responsive.add(property);
        const cssProperty = property.replace(/[A-Z]/g, (part) => '-' + part.toLowerCase());
        const values = Array.isArray(value) ? Object.fromEntries(value.map((item, index) => [['base','sm','md','lg','xl','2xl'][index],item])) : value;
        for (const [breakpoint, item] of Object.entries(values)) {
          const converted = cssValue(property, item);
          if (converted !== undefined) style[`--bm-${cssProperty}-${breakpoint}`] = typeof converted === 'number' && !['opacity','flex','fontWeight','zIndex','order'].includes(property) ? `${converted}px` : converted;
        }
      } else {
        style[property] = cssValue(property, value);
      }
      if (property === 'borderWidth' || property === 'borderBottomWidth' || property === 'borderTopWidth') style.borderStyle = 'solid';
    } else if (!propSkips.has(key) && !key.startsWith('_')) {
      dom[key] = value;
    }
  }
  if (props.isNumeric) style.textAlign = 'right';
  if (props.isTruncated) Object.assign(style, { overflow:'hidden', whiteSpace:'nowrap', textOverflow:'ellipsis' });
  return {
    ...dom, style: { ...style, ...props.style },
    className: [props.className, ...Array.from(responsive, (property) => 'bm-r-' + property)].filter(Boolean).join(' '),
  };
}

function element(tag, className = '') {
  return forwardRef(function BusinessElement({ as: Component = tag, children, ...props }, ref) {
    const converted = viewProps(props);
    return <Component {...converted} ref={ref} className={`${className} ${converted.className}`}>{children}</Component>;
  });
}

export const Box = element('div');
export const Text = element('p', 'bm-text');
export const Stack = element('div', 'bm-stack');
export const VStack = element('div', 'bm-stack bm-vstack');
export const HStack = element('div', 'bm-hstack');
export const Flex = element('div', 'bm-flex');
export const Grid = element('div', 'bm-grid');
export const Center = element('div', 'bm-center');
export const FormHelperText = element('small', 'bm-help');
export const FormErrorMessage = element('small', 'bm-field-error');
export const Code = element('code', 'bm-code');
export const UnorderedList = element('ul', 'bm-list');
export const ListItem = element('li');
export const Divider = element('hr', 'bm-divider');
export const Stat = element('div', 'bm-stat');
export const StatLabel = element('div', 'bm-stat-label');
export const StatNumber = element('div', 'bm-stat-number');
export const StatHelpText = element('small', 'bm-help');
export const TableContainer = element('div', 'bm-table-scroll');
export const Thead = element('thead');
export const Tbody = element('tbody');
export const Tr = element('tr');
export const Th = element('th');
export const Td = element('td');
export const Image = element('img', 'bm-image');
export const Link = element('a', 'bm-link');
export const AlertTitle = element('strong');
export const AlertDescription = element('div');
export const AlertIcon = () => <CircleAlert className="size-4 shrink-0" aria-hidden="true" />;
export const Alert = ({ status = 'info', ...props }) => <Box role={status === 'error' ? 'alert' : 'status'} {...props} className={`bm-alert bm-tone-${status}`} />;
export const Spinner = ({ label, ...props }) => <Box role="status" aria-label={label || 'Đang tải'} {...props} className="bm-spinner"><LoaderCircle className="size-5 animate-spin text-primary" /></Box>;
export const Progress = ({ value, ...props }) => <progress {...viewProps(props)} className="bm-progress" max={100} value={value} />;
export const Icon = forwardRef(function Icon({ as: Component, ...props }, ref) {
  return Component ? <Component {...viewProps(props)} ref={ref} aria-hidden="true" /> : null;
});
export const Heading = ({ as, size = 'md', className, ...props }) => <Box as={as || 'h2'} {...props} className={`bm-heading bm-heading-${size} ${className || ''}`} />;
export function SimpleGrid({ columns = 1, minChildWidth, ...props }) {
  const tracks = (count) => `repeat(${count}, minmax(0, 1fr))`;
  const gridTemplateColumns = minChildWidth ? `repeat(auto-fit, minmax(min(${minChildWidth}, 100%), 1fr))` :
    typeof columns === 'object' ? Object.fromEntries(Object.entries(columns).map(([breakpoint, count]) => [breakpoint, tracks(count)])) : tracks(columns);
  return <Grid gridTemplateColumns={gridTemplateColumns} {...props} />;
}
export const Table = ({ className, variant, ...props }) => <Box as="table" {...props} className={`bm-table ${variant === 'striped' ? 'bm-striped' : ''} ${className || ''}`} />;
export const Badge = ({ colorScheme = 'gray', ...props }) => <UIBadge {...viewProps(props)} className={`bm-badge bm-tone-${colorScheme} ${props.className || ''}`}>{props.children}</UIBadge>;

const buttonVariants = { outline:'outline', ghost:'ghost', link:'link', unstyled:'ghost', solid:'default', darkBrand:'default', brand:'default' };
export const Button = forwardRef(function Button({ as: Component, children, type = 'button', variant, size, isLoading, loadingText, isDisabled, disabled, leftIcon, rightIcon, colorScheme, ...props }, ref) {
  const options = viewProps(props);
  const buttonSize = ['xs','sm'].includes(size) ? 'sm' : size === 'lg' ? 'lg' : 'default';
  return <UIButton ref={ref} {...options} className={`bm-button ${options.className}`}
    variant={buttonVariants[variant] || (colorScheme === 'red' ? 'destructive' : 'default')} size={buttonSize}
    disabled={isDisabled || disabled || isLoading} asChild={Boolean(Component)} type={Component ? undefined : type} aria-busy={isLoading || undefined}>
    {Component ? <Component>{children}</Component> : <>
      {isLoading ? <LoaderCircle className="animate-spin" aria-hidden="true" /> : leftIcon}
      {isLoading && loadingText ? loadingText : children}{rightIcon}
    </>}
  </UIButton>;
});
export const IconButton = forwardRef(function IconButton({ icon, children, ...props }, ref) {
  return <Button {...props} className={`bm-icon-button ${props.className || ''}`} ref={ref}>{icon || children}</Button>;
});
export const CloseButton = forwardRef(function CloseButton(props, ref) {
  return <IconButton aria-label="Đóng" variant="ghost" size="sm" {...props} ref={ref} icon={<X />} />;
});

const fieldContext = createContext({});
export function FormControl({ children, id, isRequired, isDisabled, isInvalid, isReadOnly, ...props }) {
  const generated = useId();
  const fieldId = id || generated;
  return <fieldContext.Provider value={{ id: fieldId, isRequired, isDisabled, isInvalid, isReadOnly }}>
    <Box {...props} className={`bm-field ${props.className || ''}`}>{children}</Box>
  </fieldContext.Provider>;
}
export function FormLabel({ children, ...props }) {
  const field = useContext(fieldContext);
  return <Box as="label" className="bm-label" htmlFor={field.id} {...props}>{children}{field.isRequired && <span aria-hidden="true" className="text-destructive"> *</span>}</Box>;
}
function field(Component, className) {
  return forwardRef(function Field({ children, size, isRequired, isDisabled, isReadOnly, isInvalid, ...props }, ref) {
    const context = useContext(fieldContext);
    const { placeholder, ...inputProps } = props;
    const converted = viewProps(Component === 'select' ? inputProps : props);
    const contents = Component === 'select' && placeholder ? [<option key="empty" value="">{placeholder}</option>, children] : children;
    return <Component id={context.id} {...converted} ref={ref}
      aria-required={isRequired ?? context.isRequired} aria-invalid={isInvalid ?? context.isInvalid}
      disabled={props.disabled ?? isDisabled ?? context.isDisabled} readOnly={props.readOnly ?? isReadOnly ?? context.isReadOnly}
      required={props.required ?? (props.role === 'combobox' ? undefined : isRequired ?? context.isRequired)}
      className={`${className} ${size === 'sm' || size === 'xs' ? 'bm-input-sm' : ''} ${converted.className}`}>{contents}</Component>;
  });
}
export const Input = field(UIInput, 'bm-input');
export const Select = field('select', 'bm-input bm-select');
export const Textarea = field(UITextarea, 'bm-input bm-textarea');
export const InputGroup = element('div', 'bm-input-group');
export const InputRightElement = element('div', 'bm-input-right');

const checkContext = createContext(null);
export function CheckboxGroup({ value, onChange, children }) {
  return <checkContext.Provider value={{ value, onChange }}>{children}</checkContext.Provider>;
}
export const Checkbox = forwardRef(function Checkbox({ children, value, isChecked, isIndeterminate, isDisabled, onChange, ...props }, ref) {
  const group = useContext(checkContext);
  const context = useContext(fieldContext);
  const { className, style, ...input } = viewProps(props);
  return <label className={`bm-check ${className}`} style={style}>
    <input {...input} type="checkbox" value={value} disabled={props.disabled ?? isDisabled ?? context.isDisabled}
      ref={(node) => {
        if (node) node.indeterminate = Boolean(isIndeterminate);
        if (typeof ref === 'function') ref(node);
        else if (ref) ref.current = node;
      }}
      checked={isChecked ?? (group ? group.value?.includes(value) : props.checked)}
      onChange={(event) => {
        onChange?.(event);
        if (group) group.onChange(event.target.checked ? [...group.value, value] : group.value.filter((item) => item !== value));
      }} />{children}
  </label>;
});
const radioContext = createContext(null);
export function RadioGroup({ value, onChange, children, name, ...props }) {
  const id = useId();
  return <radioContext.Provider value={{ value, onChange, name: name || id }}><Box role="radiogroup" {...props}>{children}</Box></radioContext.Provider>;
}
export function Radio({ value, children, ...props }) {
  const group = useContext(radioContext);
  return <label className="bm-check"><input {...viewProps(props)} type="radio" name={group?.name}
    checked={group ? group.value === value : undefined} value={value} onChange={() => group?.onChange(value)} />{children}</label>;
}
export const Switch = forwardRef(function Switch(props, ref) {
  return <Checkbox {...props} ref={ref} role="switch" />;
});

const modalContext = createContext({});
export function Modal({ isOpen, onClose, size = 'md', closeOnEsc = true, closeOnOverlayClick = true,
  initialFocusRef, leastDestructiveRef, children, role = 'dialog' }) {
  return <modalContext.Provider value={{ onClose, size, closeOnEsc, closeOnOverlayClick, focusRef: leastDestructiveRef || initialFocusRef, role }}>
    <Dialog open={Boolean(isOpen)} onOpenChange={(open) => { if (!open) onClose?.(); }}>{children}</Dialog>
  </modalContext.Provider>;
}
export function ModalContent({ as = 'div', children, ...props }) {
  const { size, closeOnEsc, closeOnOverlayClick, focusRef, role } = useContext(modalContext);
  return <DialogPortal><DialogOverlay /><DialogPrimitive.Content data-slot="dialog-content" asChild aria-describedby={undefined} role={role}
    className={`bm-dialog bm-dialog-${size}`} onEscapeKeyDown={(event) => { if (!closeOnEsc) event.preventDefault(); }}
    onPointerDownOutside={(event) => { if (!closeOnOverlayClick || event.target?.closest?.('[data-bm-picker]')) event.preventDefault(); }}
    onOpenAutoFocus={(event) => { if (focusRef?.current) { event.preventDefault(); focusRef.current.focus(); } }}>
    <Box as={as} {...props}>{children}</Box>
  </DialogPrimitive.Content></DialogPortal>;
}
export function ModalHeader({ children, ...props }) {
  return <DialogTitle asChild><Box as="h2" {...props} className="bm-dialog-header">{children}</Box></DialogTitle>;
}
export const ModalBody = element('div', 'bm-dialog-body');
export const ModalFooter = element('div', 'bm-dialog-footer');
export const ModalOverlay = () => null;
export function ModalCloseButton(props) {
  const { onClose } = useContext(modalContext);
  return <CloseButton {...props} className="bm-dialog-close" onClick={onClose} />;
}
export const AlertDialog = (props) => <Modal {...props} role="alertdialog" />;
export const AlertDialogContent = ModalContent;
export const AlertDialogHeader = ModalHeader;
export const AlertDialogBody = ModalBody;
export const AlertDialogFooter = ModalFooter;
export const AlertDialogOverlay = ({ children }) => children;

export function Tabs({ index, defaultIndex = 0, onChange, isLazy, children, ...props }) {
  return <UITabs value={index === undefined ? undefined : String(index)} defaultValue={String(defaultIndex)}
    onValueChange={(value) => onChange?.(Number(value))} {...viewProps(props)}>
    <lazyTabs.Provider value={Boolean(isLazy)}><div className="bm-tabs">{children}</div></lazyTabs.Provider>
  </UITabs>;
}
function tabChildren(children) {
  return Children.toArray(children).filter(isValidElement).flatMap((child) =>
    child.type === Fragment ? tabChildren(child.props.children) : [child]);
}
function indexed(children) {
  return tabChildren(children).map((child, index) =>
    <tabsIndex.Provider key={index} value={index}>{child}</tabsIndex.Provider>);
}
export const TabList = ({ children, ...props }) => <TabsList {...viewProps(props)} className="bm-tabs-list">{indexed(children)}</TabsList>;
export const TabPanels = ({ children, ...props }) => <Box {...props}>{indexed(children)}</Box>;
export function Tab({ children, isDisabled, ...props }) {
  const index = useContext(tabsIndex);
  return <TabsTrigger {...viewProps(props)} disabled={isDisabled} value={String(index)}>{children}</TabsTrigger>;
}
export function TabPanel({ children, ...props }) {
  const index = useContext(tabsIndex);
  const isLazy = useContext(lazyTabs);
  return <TabsContent forceMount={isLazy ? undefined : true} {...viewProps(props)} value={String(index)} className="bm-tab-panel">{children}</TabsContent>;
}

export const Menu = ({ children, isOpen, onClose, onOpen }) => <DropdownMenu open={isOpen} onOpenChange={(open) => open ? onOpen?.() : onClose?.()}>{children}</DropdownMenu>;
export const MenuButton = ({ as: Component = Button, ...props }) => <DropdownMenuTrigger asChild><Component {...props} /></DropdownMenuTrigger>;
export const MenuList = ({ children }) => <DropdownMenuContent align="end">{children}</DropdownMenuContent>;
export const MenuItem = ({ children, onClick, isDisabled, icon }) => <DropdownMenuItem disabled={isDisabled} onSelect={onClick}>{icon}{children}</DropdownMenuItem>;

const popoverContext = createContext(null);
export function Popover({ children, isOpen, onClose, onOpen }) {
  const [open, setOpen] = useState(false);
  function change(value) {
    setOpen(value);
    if (value) onOpen?.();
    else onClose?.();
  }
  return <popoverContext.Provider value={() => change(false)}><UIPopover open={isOpen ?? open} onOpenChange={change}>{children}</UIPopover></popoverContext.Provider>;
}
export const PopoverTrigger = ({ children }) => <UIPopoverTrigger asChild>{children}</UIPopoverTrigger>;
export const PopoverContent = ({ children, ...props }) => <UIPopoverContent {...viewProps(props)} className="bm-popover">{children}</UIPopoverContent>;
export const PopoverHeader = element('header', 'bm-popover-header');
export const PopoverBody = element('div');
export const PopoverArrow = () => null;
export function PopoverCloseButton() {
  const close = useContext(popoverContext);
  return <CloseButton className="bm-dialog-close" onClick={close} />;
}

export function Tooltip({ label, children }) {
  if (!label) return children;
  return <UITooltip><TooltipTrigger asChild>{children}</TooltipTrigger><TooltipContent>{label}</TooltipContent></UITooltip>;
}

export function Portal({ children }) {
  return createPortal(children, document.body);
}

export function usePopper({ enabled }) {
  const [anchor, referenceRef] = useState(null);
  const [position, setPosition] = useState({});
  useLayoutEffect(() => {
    if (!enabled || !anchor) return;
    const update = () => {
      const bounds = anchor.getBoundingClientRect();
      const opensAbove = window.innerHeight - bounds.bottom < 200 && bounds.top > 200;
      setPosition({ position:'fixed', left:bounds.left, width:bounds.width,
        top:opensAbove ? undefined : bounds.bottom + 4,
        bottom:opensAbove ? window.innerHeight - bounds.top + 4 : undefined });
    };
    update();
    window.addEventListener('scroll', update, true);
    window.addEventListener('resize', update);
    return () => {
      window.removeEventListener('scroll', update, true);
      window.removeEventListener('resize', update);
    };
  }, [enabled, anchor]);
  return { referenceRef, getPopperProps: () => ({ style:position }) };
}
export function useToast() {
  return useCallback(({ title, description, status = 'info', duration }) => {
    const show = { success:toast.success, error:toast.error, warning:toast.warning, info:toast.info }[status] || toast;
    return show(title, { description, duration });
  }, []);
}
export function useDisclosure(options = {}) {
  const [open, setOpen] = useState(Boolean(options.defaultIsOpen));
  const onOpen = useCallback(() => setOpen(true), []);
  const onClose = useCallback(() => setOpen(false), []);
  const onToggle = useCallback(() => setOpen((value) => !value), []);
  return { isOpen:open, onOpen, onClose, onToggle };
}
export function useColorModeValue(light, dark) {
  return useTheme().resolvedTheme === 'dark' ? dark : light;
}
