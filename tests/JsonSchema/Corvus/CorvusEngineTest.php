<?php

declare(strict_types=1);

namespace BEAR\Resource\JsonSchema\Corvus;

use BEAR\Resource\Exception\JsonSchemaNotFoundException;
use BEAR\Resource\Exception\UnsupportedSchemaException;
use BEAR\Resource\JsonSchema\JsonSchemaErrorMapper;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;
use stdClass;

use function array_column;
use function array_fill;
use function array_fill_keys;
use function array_key_first;
use function array_map;
use function array_reverse;
use function dirname;
use function extension_loaded;
use function file_get_contents;
use function file_put_contents;
use function filemtime;
use function glob;
use function is_dir;
use function json_decode;
use function json_encode;
use function mkdir;
use function rmdir;
use function sys_get_temp_dir;
use function tempnam;
use function touch;
use function uniqid;
use function unlink;

/** @psalm-type Row = array{property: string, pointer: string, message: string, constraint: array{name: string, params: array<string, mixed>}} */
class CorvusEngineTest extends TestCase
{
    private const D4 = '"$schema":"http://json-schema.org/draft-04/schema#"';
    private const D7 = '"$schema":"http://json-schema.org/draft-07/schema#"';
    private const D20 = '"$schema":"https://json-schema.org/draft/2020-12/schema"';

    private CorvusEngine $engine;
    private string $order;
    private string $request;

    /** @var list<string> */
    private array $dirs = [];

    protected function setUp(): void
    {
        if (! extension_loaded('corvus_json_schema')) {
            $this->markTestSkipped('corvus_json_schema extension is not loaded.');
        }

        $this->engine = new CorvusEngine();
        $dir = dirname(__DIR__, 2) . '/Fake/corvus_schema';
        $this->order = $dir . '/order.json';
        $this->request = $dir . '/request.json';
    }

    public function testValidResponse(): void
    {
        $body = $this->body('{"id":1,"price":{"amount":10,"currency":"JPY"},"tags":["a"],"contact":"a@example.com","meta":{}}');

        $this->assertSame([], $this->response($body, $this->order));
    }

    public function testRefAcrossFiles(): void
    {
        $errors = $this->response($this->body('{"id":1,"price":{"amount":0,"currency":"jpy"}}'), $this->order);

        $this->assertSame(['/price/amount', '/price/currency'], array_column($errors, 'pointer'));
        $this->assertSame(['minimum', 'pattern'], $this->names($errors));
        $this->assertSame(['minimum' => 1], $errors[0]['constraint']['params']);
        $this->assertSame(['pattern' => '^[A-Z]{3}$'], $errors[1]['constraint']['params']);
        $this->assertSame('price.amount', $errors[0]['property']);
    }

    public function testRequiredIsReportedAtTheMissingProperty(): void
    {
        $errors = $this->response($this->body('{"id":1}'), $this->order);

        $this->assertSame('/price', $errors[0]['pointer']);
        $this->assertSame('required', $errors[0]['constraint']['name']);
        $this->assertSame(['property' => 'price'], $errors[0]['constraint']['params']);
    }

    public function testAdditionalPropertyIsReportedAtTheParent(): void
    {
        $errors = $this->response($this->body('{"id":1,"price":{"amount":1,"currency":"JPY"},"zz":1}'), $this->order);

        $this->assertSame('', $errors[0]['pointer']);
        $this->assertSame('additionalProp', $errors[0]['constraint']['name']);
        $this->assertSame(['property' => 'zz'], $errors[0]['constraint']['params']);
    }

    public function testHttpsDraft04SchemaIdSelectsDraft04(): void
    {
        // Draft-04 boolean exclusiveMinimum: 1 is excluded. Under the 2020-12 fallback this keyword would not behave so.
        $errors = $this->response($this->body('{"id":1,"price":{"amount":1,"currency":"JPY"},"rank":1}'), $this->order);

        $this->assertSame(['exclusiveMinimum'], $this->names($errors));
        $this->assertSame(['minimum' => 1], $errors[0]['constraint']['params']);
    }

    public function testMinItemsParamsCarryFound(): void
    {
        $errors = $this->response($this->body('{"id":1,"price":{"amount":1,"currency":"JPY"},"tags":[]}'), $this->order);

        $this->assertSame(['minItems' => 1, 'found' => 0], $errors[0]['constraint']['params']);
    }

    public function testAnyOfIsOneError(): void
    {
        $errors = $this->response($this->body('{"id":1,"price":{"amount":1,"currency":"JPY"},"contact":null}'), $this->order);

        $this->assertSame(['anyOf'], $this->names($errors));
        $this->assertSame('/contact', $errors[0]['pointer']);
    }

    public function testTypeParamsMatchJustinrainbowWording(): void
    {
        $errors = $this->response($this->body('{"id":"x","price":{"amount":1,"currency":"JPY"}}'), $this->order);

        $this->assertSame(['found' => 'string', 'expected' => 'an integer'], $errors[0]['constraint']['params']);
        $this->assertSame('String value found, but an integer is required', $errors[0]['message']);
    }

    public function testEmptyObjectAndEmptyArrayAreDistinct(): void
    {
        $this->assertSame([], $this->response($this->body('{"id":1,"price":{"amount":1,"currency":"JPY"},"meta":{}}'), $this->order));

        $errors = $this->response($this->body('{"id":1,"price":{"amount":1,"currency":"JPY"},"meta":[]}'), $this->order);
        $this->assertSame(['type'], $this->names($errors));
        $this->assertSame('/meta', $errors[0]['pointer']);
    }

    public function testRequestWithoutArgumentsIsAnObject(): void
    {
        $errors = $this->request([], $this->request);

        $this->assertSame(['required'], $this->names($errors));
    }

    public function testRequestStringsAreCoercedToDeclaredScalarTypes(): void
    {
        $arguments = ['id' => '12', 'price' => '1.5', 'active' => 'true', 'code' => '007', 'either' => '3'];

        $this->assertSame([], $this->request($arguments, $this->request));
    }

    public function testRequestCoercionLeavesUncastableAndStringTypedValues(): void
    {
        $errors = $this->request(['id' => 'abc', 'active' => 'yes', 'code' => 5], $this->request);

        $this->assertSame(['/id', '/active', '/code'], array_column($errors, 'pointer'));
        $this->assertSame(['type', 'type', 'type'], $this->names($errors));
    }

    public function testRequestCoercionDoesNotMaskSchemaConstraints(): void
    {
        $errors = $this->request(['id' => '0'], $this->request);

        $this->assertSame(['minimum'], $this->names($errors));
    }

    public function testErrorMessageTemplatesRenderEngineParams(): void
    {
        $errors = $this->response($this->body('{"id":0,"price":{"amount":1,"currency":"JPY"},"note":"too long"}'), $this->order);
        $schema = json_decode((string) file_get_contents($this->order));
        $this->assertInstanceOf(stdClass::class, $schema);

        $mapper = new JsonSchemaErrorMapper();
        $messages = [];
        foreach ($errors as $error) {
            $messages[] = $mapper->toJsonSchemaError($error, $schema)->message;
        }

        $this->assertSame(['Id must be at least 1.', 'Note must be at most 5 characters.'], $messages);
    }

    public function testValidatorIsRecompiledWhenTheSchemaFileChanges(): void
    {
        $file = tempnam(sys_get_temp_dir(), 'corvus-schema-');
        $this->assertNotFalse($file);

        try {
            file_put_contents($file, '{"type":"object","required":["a"]}');
            $this->assertCount(1, $this->response(new stdClass(), $file));

            file_put_contents($file, '{"type":"object"}');
            touch($file, 2_000_000_000);
            $this->assertSame([], $this->response(new stdClass(), $file));
        } finally {
            unlink($file);
        }
    }

    public function testHttpsDraft04IsHonouredInReferencedDocuments(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"properties":{"a":{"$ref":"ref.json"}}}', 'ref.json' => '{"$schema":"https://json-schema.org/draft-04/schema#","minimum":1,"exclusiveMinimum":true}']);

        $this->assertSame(['exclusiveMinimum'], $this->names($this->response($this->body('{"a":1}'), $dir . '/root.json')));
        $this->assertSame([], $this->response($this->body('{"a":2}'), $dir . '/root.json'));
    }

    public function testRootDialectDoesNotLeakIntoReferencedDocuments(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"$schema":"https://json-schema.org/draft-04/schema#","properties":{"a":{"$ref":"ref.json"}}}', 'ref.json' => '{"exclusiveMinimum":1}']);

        $this->assertSame(['exclusiveMinimum'], $this->names($this->response($this->body('{"a":1}'), $dir . '/root.json')));
    }

    public function testValidatorIsRecompiledWhenAReferencedFileChanges(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"properties":{"a":{"$ref":"ref.json"}}}', 'ref.json' => '{"type":"integer"}']);
        $this->assertCount(1, $this->response($this->body('{"a":"x"}'), $dir . '/root.json'));

        $mtime = (int) filemtime($dir . '/ref.json');
        file_put_contents($dir . '/ref.json', '{"type":"string"}');
        touch($dir . '/ref.json', $mtime);

        $this->assertSame([], $this->response($this->body('{"a":"x"}'), $dir . '/root.json'));
    }

    public function testErrorParamsSurviveARootRef(): void
    {
        $errors = $this->response($this->body('{"id":"x"}'), dirname(__DIR__, 2) . '/Fake/corvus_schema/root_ref.json');

        $this->assertSame('String value found, but an integer is required', $errors[0]['message']);
        $this->assertSame(['found' => 'string', 'expected' => 'an integer'], $errors[0]['constraint']['params']);
    }

    public function testRequestCoercionResolvesRefsAgainstTheRootRefTarget(): void
    {
        $file = dirname(__DIR__, 2) . '/Fake/corvus_schema/root_ref.json';

        $this->assertSame([], $this->request(['id' => '5'], $file));
    }

    public function testBooleanExclusiveBoundWithoutSchemaIsRejected(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"properties":{"a":{"minimum":1,"exclusiveMinimum":true}}}']);

        $this->expectException(UnsupportedSchemaException::class);
        $this->expectExceptionMessage('draft-04');
        $this->response($this->body('{"a":1}'), $dir . '/root.json');
    }

    public function testBooleanExclusiveBoundWithoutSchemaIsRejectedInReferencedDocuments(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"properties":{"a":{"$ref":"ref.json"}}}', 'ref.json' => '{"maximum":1,"exclusiveMaximum":true}']);

        $this->expectException(UnsupportedSchemaException::class);
        $this->response($this->body('{"a":1}'), $dir . '/root.json');
    }

    public function testErrorParamsSurviveARootRefWithSiblings(): void
    {
        $dir = $this->schemaDir([
            'root.json' => '{"$schema":"https://json-schema.org/draft/2020-12/schema","$ref":"sub.json","properties":{"name":{"type":"string"}}}',
            'sub.json' => '{"properties":{"id":{"type":"integer"}}}',
        ]);
        $errors = $this->response($this->body('{"id":"x","name":5}'), $dir . '/root.json');

        $this->assertSame(['/name', '/id'], array_column($errors, 'pointer'));
        $this->assertSame(['found' => 'integer', 'expected' => 'a string'], $errors[0]['constraint']['params']);
        $this->assertSame(['found' => 'string', 'expected' => 'an integer'], $errors[1]['constraint']['params']);
    }

    public function testDraft07RefIgnoresShadowingSiblings(): void
    {
        $dir = $this->schemaDir([
            'root.json' => '{"$schema":"http://json-schema.org/draft-07/schema#","$ref":"sub.json","properties":{"id":{"type":"string"}}}',
            'sub.json' => '{"properties":{"id":{"type":"integer"},"n":{"$ref":"#/definitions/n","type":"string"}},"definitions":{"n":{"minimum":10}}}',
        ]);
        $errors = $this->response($this->body('{"id":"x","n":5}'), $dir . '/root.json');

        $this->assertSame(['type', 'minimum'], $this->names($errors));
        $this->assertSame(['found' => 'string', 'expected' => 'an integer'], $errors[0]['constraint']['params']);
        $this->assertSame(['minimum' => 10], $errors[1]['constraint']['params']);
    }

    public function testFalseSchemaUnderAPropertyNamedLikeAKeyword(): void
    {
        $names = ['pattern', 'required', 'additionalProperties', 'unevaluatedProperties', 'additionalItems', 'items', 'dependencies', 'dependentRequired'];
        $properties = (object) array_fill_keys($names, false);
        $properties->a = (object) ['$ref' => '#/definitions/no'];
        $dir = $this->schemaDir(['root.json' => (string) json_encode(['properties' => $properties, 'definitions' => ['no' => false]])]);
        $errors = $this->response((object) array_fill_keys([...$names, 'a'], 1), $dir . '/root.json');

        $pointers = array_map(static fn (string $name): string => '/' . $name, [...$names, 'a']);
        $this->assertSame($pointers, array_column($errors, 'pointer'));
        $this->assertSame(array_fill(0, 9, ['name' => 'false', 'params' => []]), array_column($errors, 'constraint'));
    }

    public function testConstFalseIsAConstFailure(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"properties":{"a":{"const":false}}}']);
        $errors = $this->response($this->body('{"a":true}'), $dir . '/root.json');

        $this->assertSame([['name' => 'const', 'params' => ['const' => false]]], array_column($errors, 'constraint'));
    }

    public function testAnchorRefKeepsParamsAndCoercion(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"$schema":"https://json-schema.org/draft/2020-12/schema","$defs":{"id":{"$anchor":"identifier","type":"integer","minimum":10}},"properties":{"id":{"$ref":"#identifier"}}}']);

        $errors = $this->response($this->body('{"id":5}'), $dir . '/root.json');
        $this->assertSame(['minimum' => 10], $errors[0]['constraint']['params']);
        $this->assertSame([], $this->request(['id' => '15'], $dir . '/root.json'));
    }

    public function testEmbeddedIdRefKeepsParams(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"$schema":"http://json-schema.org/draft-07/schema#","definitions":{"root":{"$id":"sub/base.json","definitions":{"id":{"minimum":10}},"properties":{"id":{"$ref":"#/definitions/id"}}}},"$ref":"sub/base.json"}']);
        $errors = $this->response($this->body('{"id":5}'), $dir . '/root.json');

        $this->assertSame([['name' => 'minimum', 'params' => ['minimum' => 10]]], array_column($errors, 'constraint'));
    }

    public function testUnknownAnnotationIsNotScannedForDraft04Bounds(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"type":"object","x-example":{"exclusiveMinimum":true}}']);

        $this->assertSame([], $this->response($this->body('{}'), $dir . '/root.json'));
    }

    public function testUnrepresentableNumericArgumentsStayStrings(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"properties":{"i":{"type":"integer"},"n":{"type":"number","maximum":1}}}']);
        $errors = $this->request(['i' => '9223372036854775808', 'n' => '1e999'], $dir . '/root.json');

        $this->assertSame(['/i', '/n'], array_column($errors, 'pointer'));
        $this->assertSame(['type', 'type'], $this->names($errors));
    }

    public function testPropertyNamedExclusiveMinimumIsNotADraft04Bound(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"properties":{"exclusiveMinimum":true},"$defs":{"exclusiveMaximum":false}}']);

        $this->assertSame([], $this->response($this->body('{"exclusiveMinimum":1}'), $dir . '/root.json'));
    }

    public function testBooleanExclusiveBoundUnderAPropertyNamedDefaultIsRejected(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"properties":{"default":{"minimum":1,"exclusiveMinimum":true}}}']);

        $this->expectException(UnsupportedSchemaException::class);
        $this->response($this->body('{"default":1}'), $dir . '/root.json');
    }

    public function testMissingRootSchemaFileThrows(): void
    {
        $this->expectException(JsonSchemaNotFoundException::class);
        $this->response(new stdClass(), sys_get_temp_dir() . '/corvus-missing-' . uniqid() . '.json');
    }

    public function testChainedRootRefsAreFollowed(): void
    {
        $dir = $this->schemaDir([
            'a.json' => '{"$ref":"b.json"}',
            'b.json' => '{"$ref":"c.json"}',
            'c.json' => '{"type":"object","properties":{"id":{"type":"integer","minimum":10}}}',
        ]);

        $errors = $this->response($this->body('{"id":5}'), $dir . '/a.json');
        $this->assertSame(['minimum' => 10], $errors[0]['constraint']['params']);
        $this->assertSame([], $this->request(['id' => '15'], $dir . '/a.json'));
    }

    public function testUnevaluatedPropertiesIsReportedPerProperty(): void
    {
        $dir = $this->schemaDir(['root.json' => '{"$schema":"https://json-schema.org/draft/2020-12/schema","properties":{"a":{"type":"integer"}},"unevaluatedProperties":false}']);
        $errors = $this->response($this->body('{"a":1,"zz":2}'), $dir . '/root.json');

        $this->assertCount(1, $errors);
        $this->assertSame('/zz', $errors[0]['pointer']);
        $this->assertSame(['found' => 'zz'], $errors[0]['constraint']['params']);
        $this->assertSame('The property zz is not evaluated and the definition does not allow unevaluated properties', $errors[0]['message']);
    }

    public function testUnevaluatedItemsIsReportedPerItem(): void
    {
        $dir = $this->schemaDir(['root.json' => '{' . self::D20 . ',"properties":{"arr":{"prefixItems":[{"type":"integer"}],"unevaluatedItems":false}}}']);
        $errors = $this->response($this->body('{"arr":[1,2]}'), $dir . '/root.json');

        $this->assertCount(1, $errors);
        $this->assertSame('arr[1]', $errors[0]['property']);
        $this->assertSame('The item at index 1 is not evaluated and the definition does not allow unevaluated items', $errors[0]['message']);
    }

    public function testDynamicRefAcrossDocumentsUsesTheCorvusMessage(): void
    {
        $dir = $this->schemaDir([
            'strict.json' => '{' . self::D20 . ',"$id":"strict.json","$dynamicAnchor":"node","$ref":"tree.json","properties":{"name":{"maxLength":3}},"unevaluatedProperties":false}',
            'tree.json' => '{' . self::D20 . ',"$id":"tree.json","$dynamicAnchor":"node","type":"object","properties":{"name":{"type":"string","maxLength":99},"children":{"type":"array","items":{"$dynamicRef":"#node"}}}}',
        ]);
        $errors = $this->response($this->body('{"name":"ab","children":[{"name":"toolong"}]}'), $dir . '/strict.json');

        $this->assertSame(['name' => 'maxLength', 'params' => []], $errors[0]['constraint']);
        $this->assertStringContainsString("'3'", $errors[0]['message']);
    }

    /**
     * @param array<string, string>                             $files    the first one is the root
     * @param list<array{string, string, array<string, mixed>}> $expected [pointer, constraint name, params]
     */
    #[DataProvider('responseCases')]
    public function testResponseErrorsFollowTheSchemaPosition(array $files, string $data, array $expected): void
    {
        $errors = $this->response($this->body($data), $this->schemaDir($files) . '/' . array_key_first($files));

        $this->assertSame($expected, array_map(static fn (array $error): array => [$error['pointer'], $error['constraint']['name'], $error['constraint']['params']], $errors));
    }

    /** @return array<string, array{array<string, string>, string, list<array{string, string, array<string, mixed>}>}> */
    public static function responseCases(): array
    {
        $max3 = '{' . self::D7 . ',"properties":{"q":{"maximum":3}}}';
        $max1000 = '{' . self::D7 . ',"properties":{"q":{"maximum":1000}}}';

        return [
            'embedded $id off the evaluation path' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$ref":"#/definitions/s/definitions/t"}},"definitions":{"s":{"$id":"sub/s.json","definitions":{"t":{"properties":{"p":{"$ref":"b.json"}}}}}}}', 'sub/b.json' => $max3, 'b.json' => $max1000],
                '{"a":{"p":{"q":7}}}',
                [['/a/p/q', 'maximum', ['maximum' => 3]]],
            ],
            'embedded $id on the evaluation path' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$ref":"#/definitions/s"}},"definitions":{"s":{"$id":"sub/s.json","properties":{"p":{"$ref":"b.json"}}}}}', 'sub/b.json' => $max3, 'b.json' => $max1000],
                '{"a":{"p":{"q":7}}}',
                [['/a/p/q', 'maximum', ['maximum' => 3]]],
            ],
            'root $id moving the base' => [
                ['r.json' => '{' . self::D7 . ',"$id":"sub/r.json","properties":{"p":{"$ref":"b.json"}}}', 'sub/b.json' => $max3, 'b.json' => $max1000],
                '{"p":{"q":7}}',
                [['/p/q', 'maximum', ['maximum' => 3]]],
            ],
            'root $id of a referenced file' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$ref":"x.json"}}}', 'x.json' => '{' . self::D7 . ',"$id":"sub/x.json","properties":{"p":{"$ref":"b.json"}}}', 'sub/b.json' => $max3, 'b.json' => $max1000],
                '{"a":{"p":{"q":7}}}',
                [['/a/p/q', 'maximum', ['maximum' => 3]]],
            ],
            'root $id naming the file itself' => [
                ['r.json' => '{' . self::D7 . ',"$id":"r.json","properties":{"p":{"$ref":"b.json"}}}', 'b.json' => $max3],
                '{"p":{"q":7}}',
                [['/p/q', 'maximum', ['maximum' => 3]]],
            ],
            'fragment-only $id' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$ref":"#s"}},"definitions":{"s":{"$id":"#s","properties":{"p":{"$ref":"b.json"}}}}}', 'b.json' => $max3],
                '{"a":{"p":{"q":7}}}',
                [['/a/p/q', 'maximum', ['maximum' => 3]]],
            ],
            'absolute http $ref to an embedded resource' => [
                ['r.json' => '{' . self::D7 . ',"$id":"http://example.com/root.json","properties":{"a":{"$ref":"http://example.com/int.json"}},"definitions":{"i":{"$id":"http://example.com/int.json","type":"integer"}}}'],
                '{"a":"2"}',
                [['/a', 'type', ['found' => 'string', 'expected' => 'an integer']]],
            ],
            'relative $ref against an http $id' => [
                ['r.json' => '{' . self::D7 . ',"$id":"http://example.com/root.json","properties":{"a":{"$ref":"int.json"}},"definitions":{"i":{"$id":"http://example.com/int.json","type":"integer"}}}'],
                '{"a":"2"}',
                [['/a', 'type', []]],
            ],
            'fragment $ref under an http $id' => [
                ['r.json' => '{' . self::D7 . ',"$id":"https://example.com/user.json","properties":{"age":{"$ref":"#/definitions/age"}},"definitions":{"age":{"maximum":3}}}'],
                '{"age":9}',
                [['/age', 'maximum', ['maximum' => 3]]],
            ],
            'dependency without params' => [
                ['r.json' => '{' . self::D7 . ',"$id":"http://example.com/root.json","properties":{"o":{"$ref":"o.json"}},"definitions":{"o":{"$id":"http://example.com/o.json","dependencies":{"a":["b"]}}}}'],
                '{"o":{"a":1}}',
                [['/o', 'dependencies', []]],
            ],
            'dependentRequired without params' => [
                ['r.json' => '{' . self::D20 . ',"$id":"http://example.com/root.json","properties":{"o":{"$ref":"o.json"}},"$defs":{"o":{"$id":"http://example.com/o.json","dependentRequired":{"a":["b"]}}}}'],
                '{"o":{"a":1}}',
                [['/o', 'dependencies', []]],
            ],
            'property named $ref in draft-07' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"$ref":{"type":"string"},"a":{"maximum":3}}}'],
                '{"a":9}',
                [['/a', 'maximum', ['maximum' => 3]]],
            ],
            '$id beside $ref in draft-07' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$id":"sub/","$ref":"x.json"}}}', 'x.json' => '{' . self::D7 . ',"maximum":3}', 'sub/x.json' => '{' . self::D7 . ',"maximum":100}'],
                '{"a":200}',
                [['/a', 'maximum', ['maximum' => 3]]],
            ],
            '$id beside $ref in 2020-12' => [
                ['r.json' => '{' . self::D20 . ',"properties":{"a":{"$id":"sub/","$ref":"x.json"}}}', 'x.json' => '{' . self::D20 . ',"maximum":3}', 'sub/x.json' => '{' . self::D20 . ',"maximum":100}'],
                '{"a":200}',
                [['/a', 'maximum', ['maximum' => 100]]],
            ],
            'anchor named twice by $anchor' => [
                ['r.json' => '{' . self::D20 . ',"properties":{"a":{"$ref":"#t"}},"$defs":{"i":{"$anchor":"t","maximum":3},"j":{"$anchor":"t","maximum":100}}}'],
                '{"a":200}',
                [['/a', 'maximum', ['maximum' => 3]]],
            ],
            'anchor named by $anchor and $id' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$ref":"#t"}},"definitions":{"i":{"$anchor":"t","maximum":3},"j":{"$id":"#t","maximum":100}}}'],
                '{"a":200}',
                [['/a', 'maximum', []]],
            ],
            '$id anchor beside $ref in draft-07' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$ref":"#t"}},"definitions":{"i":{"$id":"#t","$ref":"#/definitions/k"},"j":{"$id":"#t","maximum":100},"k":{"maximum":3}}}'],
                '{"a":200}',
                [['/a', 'maximum', ['maximum' => 100]]],
            ],
            'embedded resource with its own $schema' => [
                ['r.json' => '{' . self::D20 . ',"properties":{"o":{"$ref":"emb.json"}},"$defs":{"e":{"$id":"emb.json",' . self::D7 . ',"properties":{"a":{"$ref":"#/definitions/b","maximum":100}},"definitions":{"b":{"maximum":3}}}}}'],
                '{"o":{"a":200}}',
                [['/o/a', 'maximum', []]],
            ],
            'bundled resource repeating the root $schema' => [
                ['r.json' => '{' . self::D20 . ',"$id":"https://example.com/root","properties":{"u":{"$ref":"https://example.com/user"}},"$defs":{"https://example.com/user":{' . self::D20 . ',"$id":"https://example.com/user","properties":{"age":{"maximum":3},"addr":{"$ref":"#/$defs/addr"}},"$defs":{"addr":{"properties":{"zip":{"maxLength":2}}}}}}}'],
                '{"u":{"age":200,"addr":{"zip":"12345"}}}',
                [['/u/age', 'maximum', ['maximum' => 3]], ['/u/addr/zip', 'maxLength', ['maxLength' => 2]]],
            ],
            '$id beside $ref under an embedded 2020-12 $schema' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$ref":"#/definitions/e"}},"definitions":{"e":{"$id":"sub/emb.json",' . self::D20 . ',"$ref":"int.json","maximum":100}}}', 'int.json' => '{' . self::D7 . ',"maximum":1000}', 'sub/int.json' => '{' . self::D7 . ',"maximum":3000}'],
                '{"a":5000}',
                [['/a', 'maximum', []], ['/a', 'maximum', []]],
            ],
            'pointer through an annotation with $id' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$ref":"#/x-stuff/s/definitions/t"}},"x-stuff":{"s":{"$id":"sub/s.json","definitions":{"t":{"$ref":"x.json"}}}}}', 'x.json' => '{' . self::D7 . ',"maximum":3}', 'sub/x.json' => '{' . self::D7 . ',"maximum":100}'],
                '{"a":200}',
                [['/a', 'maximum', []]],
            ],
            '$dynamicRef in one document' => [
                ['r.json' => '{' . self::D20 . ',"$dynamicAnchor":"node","type":"object","properties":{"v":{"maximum":3},"next":{"$dynamicRef":"#node"}}}'],
                '{"v":1,"next":{"v":9}}',
                [['/next/v', 'maximum', ['maximum' => 3]]],
            ],
            'unevaluatedProperties at the root' => [
                ['r.json' => '{' . self::D20 . ',"type":"object","properties":{"a":{}},"unevaluatedProperties":false}'],
                '{"a":1,"x":2}',
                [['/x', 'unevaluatedProperties', ['found' => 'x']]],
            ],
            'nested unevaluatedProperties' => [
                ['r.json' => '{' . self::D20 . ',"properties":{"o":{"type":"object","properties":{"a":{}},"unevaluatedProperties":false}}}'],
                '{"o":{"a":1,"x":2}}',
                [['/o/x', 'unevaluatedProperties', ['found' => 'x']]],
            ],
            'unevaluatedItems' => [
                ['r.json' => '{' . self::D20 . ',"properties":{"arr":{"prefixItems":[{"type":"integer"}],"unevaluatedItems":false}}}'],
                '{"arr":[1,2,3]}',
                [['/arr/1', 'unevaluatedItems', ['index' => 1]], ['/arr/2', 'unevaluatedItems', ['index' => 2]]],
            ],
            'minContains' => [
                ['r.json' => '{' . self::D20 . ',"properties":{"arr":{"contains":{"type":"integer"},"minContains":2}}}'],
                '{"arr":[1,"a"]}',
                [['/arr', 'contains', ['minContains' => 2]]],
            ],
            'maxContains' => [
                ['r.json' => '{' . self::D20 . ',"properties":{"arr":{"contains":{"type":"integer"},"maxContains":1}}}'],
                '{"arr":[1,2]}',
                [['/arr', 'contains', ['maxContains' => 1]]],
            ],
            'tuple items' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"arr":{"items":[{"type":"integer"}]}}}'],
                '{"arr":["x"]}',
                [['/arr/0', 'type', ['found' => 'string', 'expected' => 'an integer']]],
            ],
        ];
    }

    /**
     * @param array<string, string>                             $files     the first one is the root
     * @param array<string, string>                             $arguments
     * @param list<array{string, string, array<string, mixed>}> $expected  [pointer, constraint name, params]
     */
    #[DataProvider('requestCases')]
    public function testRequestCoercionFollowsTheSchemaPosition(array $files, array $arguments, array $expected): void
    {
        $errors = $this->request($arguments, $this->schemaDir($files) . '/' . array_key_first($files));

        $this->assertSame($expected, array_map(static fn (array $error): array => [$error['pointer'], $error['constraint']['name'], $error['constraint']['params']], $errors));
    }

    /** @return array<string, array{array<string, string>, array<string, string>, list<array{string, string, array<string, mixed>}>}> */
    public static function requestCases(): array
    {
        return [
            'chain of embedded $id' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$ref":"sub/item.json"}},"definitions":{"s":{"$id":"sub/","definitions":{"b":{"$id":"item.json","type":"integer","maximum":3}}}}}'],
                ['a' => '7'],
                [['/a', 'maximum', ['maximum' => 3]]],
            ],
            'draft-04 id' => [
                ['r.json' => '{' . self::D4 . ',"properties":{"a":{"$ref":"item.json"},"b":{"$ref":"#foo"}},"definitions":{"i":{"id":"item.json","type":"integer","maximum":3},"j":{"id":"#foo","type":"integer","maximum":3}}}'],
                ['a' => '7', 'b' => '8'],
                [['/a', 'maximum', ['maximum' => 3]], ['/b', 'maximum', ['maximum' => 3]]],
            ],
            '$dynamicAnchor referenced by $ref' => [
                ['r.json' => '{' . self::D20 . ',"properties":{"a":{"$ref":"#n"}},"$defs":{"i":{"$dynamicAnchor":"n","type":"integer","maximum":3}}}'],
                ['a' => '7'],
                [['/a', 'maximum', ['maximum' => 3]]],
            ],
            'type beside $ref' => [
                ['r.json' => '{' . self::D20 . ',"properties":{"a":{"$ref":"#/$defs/pos","type":"integer"}},"$defs":{"pos":{"minimum":0}}}'],
                ['a' => '7'],
                [],
            ],
            'properties beside a root $ref' => [
                ['r.json' => '{' . self::D20 . ',"$ref":"#/$defs/base","properties":{"a":{"type":"integer"}},"$defs":{"base":{"required":["a"]}}}'],
                ['a' => '7'],
                [],
            ],
            'fragment $ref under an http $id' => [
                ['r.json' => '{' . self::D7 . ',"$id":"https://example.com/user.json","properties":{"age":{"$ref":"#/definitions/age"}},"definitions":{"age":{"type":"integer"}}}'],
                ['age' => '2'],
                [],
            ],
            'fragment $ref under a draft-04 http id' => [
                ['r.json' => '{' . self::D4 . ',"id":"http://example.com/user.json#","properties":{"age":{"$ref":"#/definitions/age"}},"definitions":{"age":{"type":"integer"}}}'],
                ['age' => '2'],
                [],
            ],
            'unknown $schema ignores $ref siblings' => [
                ['r.json' => '{"$schema":"http://json-schema.org/schema#","properties":{"a":{"$ref":"#/definitions/b","type":"integer"}},"definitions":{"b":{"type":"boolean"}}}'],
                ['a' => 'true'],
                [],
            ],
            '$id beside $ref in draft-07' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$id":"sub/","$ref":"x.json"}}}', 'x.json' => '{' . self::D7 . ',"type":"integer"}', 'sub/x.json' => '{' . self::D7 . ',"type":"boolean"}'],
                ['a' => 'true'],
                [['/a', 'type', ['found' => 'string', 'expected' => 'an integer']]],
            ],
            'anchor scoped to its resource' => [
                ['r.json' => '{' . self::D20 . ',"properties":{"a":{"$ref":"#t"}},"$defs":{"e":{"$id":"emb.json","$defs":{"t":{"$anchor":"t","type":"boolean"}}},"t":{"$anchor":"t","type":"integer"}}}'],
                ['a' => 'true'],
                [['/a', 'type', ['found' => 'string', 'expected' => 'an integer']]],
            ],
            'anchor named by $anchor and $id' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$ref":"#t"}},"definitions":{"i":{"$anchor":"t","type":"integer"},"j":{"$id":"#t","type":"boolean"}}}'],
                ['a' => 'true'],
                [['/a', 'type', []]],
            ],
            'embedded resource with its own $schema' => [
                ['r.json' => '{' . self::D20 . ',"$ref":"emb.json","$defs":{"e":{"$id":"emb.json",' . self::D7 . ',"properties":{"a":{"$ref":"#/definitions/b","type":"integer"}},"definitions":{"b":{"type":"boolean"}}}}}'],
                ['a' => 'true'],
                [['/a', 'type', []]],
            ],
            'bundled resource repeating the root $schema' => [
                ['r.json' => '{' . self::D20 . ',"properties":{"age":{"$ref":"https://example.com/age"}},"$defs":{"age":{' . self::D20 . ',"$id":"https://example.com/age","type":"integer"}}}'],
                ['age' => '2'],
                [],
            ],
            'id inside an embedded resource with its own $schema' => [
                ['r.json' => '{' . self::D20 . ',"properties":{"a":{"$ref":"inner.json"}},"$defs":{"e":{"$id":"emb.json",' . self::D7 . ',"definitions":{"x":{"$id":"inner.json","type":"boolean"}}}}}', 'inner.json' => '{' . self::D20 . ',"type":"integer"}'],
                ['a' => '1'],
                [['/a', 'type', []]],
            ],
            'draft-04 id beside $id in an embedded resource' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"a":{"$ref":"int.json"}},"definitions":{"e":{"$id":"other.json","id":"int.json",' . self::D4 . ',"type":"string"}}}', 'int.json' => '{' . self::D7 . ',"type":"integer"}'],
                ['a' => '1'],
                [],
            ],
            'surrounding whitespace' => [
                ['r.json' => '{' . self::D7 . ',"properties":{"i":{"type":"integer"},"n":{"type":"number"},"m":{"type":"number"},"z":{"type":"integer"}}}'],
                ['i' => "12\n", 'n' => ' 1.5', 'm' => '1e3 ', 'z' => '-0'],
                [
                    ['/i', 'type', ['found' => 'string', 'expected' => 'an integer']],
                    ['/n', 'type', ['found' => 'string', 'expected' => 'a number']],
                    ['/m', 'type', ['found' => 'string', 'expected' => 'a number']],
                ],
            ],
        ];
    }

    public function testObjectFoundIsReportedAsObject(): void
    {
        $errors = $this->response($this->body('{"id":{},"price":{"amount":1,"currency":"JPY"}}'), $this->order);

        $this->assertSame(['found' => 'object', 'expected' => 'an integer'], $errors[0]['constraint']['params']);
    }

    /**
     * @param array<string, string> $files
     *
     * @return string directory holding the files, removed on tear down
     */
    private function schemaDir(array $files): string
    {
        $dir = sys_get_temp_dir() . '/' . uniqid('corvus-schemas-', true);
        mkdir($dir);
        $this->dirs[] = $dir;
        foreach ($files as $name => $json) {
            $parent = dirname($dir . '/' . $name);
            if (! is_dir($parent)) {
                mkdir($parent);
                $this->dirs[] = $parent;
            }

            file_put_contents($dir . '/' . $name, $json);
        }

        return $dir;
    }

    protected function tearDown(): void
    {
        foreach (array_reverse($this->dirs) as $dir) {
            foreach (glob($dir . '/*') ?: [] as $file) {
                unlink($file);
            }

            if (! is_dir($dir)) {
                continue;
            }

            rmdir($dir);
        }
    }

    public function testBooleanFalseSchemaStillReportsAnError(): void
    {
        $file = tempnam(sys_get_temp_dir(), 'corvus-schema-');
        $this->assertNotFalse($file);

        try {
            file_put_contents($file, 'false');
            $errors = $this->response(new stdClass(), $file);
        } finally {
            unlink($file);
        }

        $this->assertCount(1, $errors);
    }

    /**
     * @param array<mixed>|stdClass $body
     *
     * @return list<Row>
     */
    private function response(array|stdClass $body, string $file): array
    {
        /** @var list<Row> $rows */
        $rows = $this->engine->validateResponse($body, $file);

        return $rows;
    }

    /**
     * @param array<string, mixed> $arguments
     *
     * @return list<Row>
     */
    private function request(array $arguments, string $file): array
    {
        /** @var list<Row> $rows */
        $rows = $this->engine->validateRequest($arguments, $file);

        return $rows;
    }

    /**
     * @param list<Row> $errors
     *
     * @return list<string>
     */
    private function names(array $errors): array
    {
        return array_column(array_column($errors, 'constraint'), 'name');
    }

    private function body(string $json): stdClass
    {
        $body = json_decode($json);
        $this->assertInstanceOf(stdClass::class, $body);

        return $body;
    }
}
