// Match the site palette while keeping syntax readable in both color modes.
function theme(backgroundColor, color, comment, keyword, string, number, functionColor) {
  return {
    plain: {color, backgroundColor},
    styles: [
      {types: ['comment', 'prolog', 'doctype'], style: {color: comment}},
      {types: ['keyword', 'operator', 'tag', 'boolean'], style: {color: keyword}},
      {types: ['string', 'char', 'attr-value', 'inserted'], style: {color: string}},
      {types: ['number', 'constant', 'deleted'], style: {color: number}},
      {types: ['function', 'class-name', 'builtin', 'attr-name', 'changed'], style: {color: functionColor}},
    ],
  };
}

module.exports = {
  light: theme('#f4f7f7', '#183431', '#536763', '#6849a5', '#087366', '#884000', '#215e93'),
  dark: theme('#22312e', '#e8f0ee', '#b4c7c2', '#c9a7f5', '#82d6b1', '#f1bd83', '#9fc8f4'),
};
